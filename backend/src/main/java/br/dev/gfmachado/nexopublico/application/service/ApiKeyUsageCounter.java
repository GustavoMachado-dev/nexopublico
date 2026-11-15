package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Conta as requisições de cada chave de API por dia (UTC), para a página de uso da conta. {@link #register} roda no
 * caminho quente (ApiKeyFilter), só incrementando um contador em memória; {@link #flush} soma os acumulados
 * ao banco em lote, de tempos em tempos. Uma descarga perdida (queda do processo) custa, no máximo, as contagens do
 * último intervalo — aceitável para um painel de uso.
 */
@Component
public class ApiKeyUsageCounter {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyUsageCounter.class);

    /** Chave do acumulador: a chave de API e o dia (UTC) em que a requisição aconteceu. */
    private record Bucket(long keyId, LocalDate day) {}

    private final ApiKeyUsagePort port;
    private final ConcurrentHashMap<Bucket, LongAdder> accumulated = new ConcurrentHashMap<>();

    public ApiKeyUsageCounter(ApiKeyUsagePort port) {
        this.port = port;
    }

    /** Uma requisição autenticada por chave: só incrementa em memória (sem banco). */
    public void register(long keyId) {
        accumulated.computeIfAbsent(new Bucket(keyId, LocalDate.now(ZoneOffset.UTC)), k -> new LongAdder()).increment();
    }

    /** Soma os contadores acumulados ao banco e os zera. Agendado; também chamável direto (testes). */
    @Scheduled(fixedDelayString = "${nexopublico.uso.flush-intervalo:60s}", initialDelayString = "60s")
    public void flush() {
        if (accumulated.isEmpty()) return;
        List<ApiKeyUsagePort.Increment> batch = new ArrayList<>();
        for (Map.Entry<Bucket, LongAdder> e : accumulated.entrySet()) {
            long n = e.getValue().sumThenReset();
            if (n > 0) batch.add(new ApiKeyUsagePort.Increment(e.getKey().keyId(), e.getKey().day(), n));
            // Remove o balde zerado; se chegou incremento entre o sumThenReset e aqui, ele reconta na próxima descarga.
            accumulated.remove(e.getKey(), e.getValue());
        }
        if (batch.isEmpty()) return;
        try {
            port.accumulate(batch);
        } catch (RuntimeException ex) {
            // Falha ao gravar: devolve as contagens para a próxima tentativa, sem derrubar o agendador.
            for (ApiKeyUsagePort.Increment i : batch) {
                accumulated.computeIfAbsent(new Bucket(i.keyId(), i.day()), k -> new LongAdder()).add(i.requestCount());
            }
            log.warn("Não foi possível gravar o uso das chaves agora ({} lotes devolvidos): {}", batch.size(), ex.toString());
        }
    }
}
