package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Pedidos novos à fila sob demanda por cliente (IP, ou prefixo /64 no IPv6) numa janela de uma hora. Sem
 * este limite, um único cliente encheria a fila global com ids inventados, e os pedidos de outros visitantes
 * esperariam atrás dos dele.
 *
 * Só em memória, como os demais contadores por IP: a chave não é gravada, e a contagem recomeça quando o
 * backend reinicia. A janela começa no primeiro pedido do cliente (expira uma hora depois dele).
 */
@Component
public class RequestsPerClient {

    static final int MAXIMO_POR_HORA = 10;
    static final Duration JANELA = Duration.ofHours(1);

    private final Cache<String, AtomicInteger> contagens = Caffeine.newBuilder()
            .expireAfterWrite(JANELA)
            .maximumSize(100_000)
            .build();

    public boolean podePedir(String cliente) {
        if (cliente == null) return true;
        AtomicInteger n = contagens.getIfPresent(cliente);
        return n == null || n.get() < MAXIMO_POR_HORA;
    }

    public void registrar(String cliente) {
        if (cliente == null) return;
        contagens.get(cliente, k -> new AtomicInteger()).incrementAndGet();
    }
}
