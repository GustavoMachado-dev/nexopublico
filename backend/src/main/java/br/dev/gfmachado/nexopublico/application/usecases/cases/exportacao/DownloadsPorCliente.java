package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Downloads da base por cliente (IP, ou prefixo /64 no IPv6) numa janela de uma hora. O limite geral da API
 * conta requisições, não bytes: sem esta cota, um IP dentro dele transferiria gigabytes por minuto. Só em
 * memória, como os demais contadores por IP. A janela começa no primeiro download do cliente.
 */
@Component
public class DownloadsPorCliente {

    static final int MAXIMO_POR_HORA = 30;

    private final Cache<String, AtomicInteger> contagens = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofHours(1))
            .maximumSize(100_000)
            .build();

    /** Conta um download; false se o cliente já chegou ao máximo da hora. Cliente desconhecido não é limitado. */
    public boolean contar(String cliente) {
        if (cliente == null) return true;
        return contagens.get(cliente, k -> new AtomicInteger()).incrementAndGet() <= MAXIMO_POR_HORA;
    }
}
