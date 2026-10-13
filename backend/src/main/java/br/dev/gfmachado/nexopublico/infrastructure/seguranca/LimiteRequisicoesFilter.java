package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de requisições por IP em /api/** (balde de fichas): cada IP tem até {@code rajada} fichas, que se
 * recompõem a {@code porMinuto} por minuto; sem ficha, a resposta é 429 com Retry-After. Em memória, por
 * instância: suficiente para uma aplicação de portfólio com uma instância.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@EnableConfigurationProperties(LimiteProperties.class)
public class LimiteRequisicoesFilter extends OncePerRequestFilter {

    private static final int LIMPAR_ACIMA_DE = 10_000;

    private final LimiteProperties limite;
    private final ConcurrentHashMap<String, Balde> baldes = new ConcurrentHashMap<>();

    public LimiteRequisicoesFilter(LimiteProperties limite) {
        this.limite = limite;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !limite.habilitado() || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long agora = System.nanoTime();
        if (baldes.size() > LIMPAR_ACIMA_DE) baldes.values().removeIf(b -> b.cheio(agora, limite));

        Balde balde = baldes.computeIfAbsent(ip(request), k -> new Balde(limite.rajada(), agora));
        long esperarSegundos = balde.consumir(agora, limite);
        if (esperarSegundos > 0) {
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader("Retry-After", String.valueOf(esperarSegundos));
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            response.setCharacterEncoding(StandardCharsets.UTF_8.name());
            response.getWriter().write("""
                    {"title":"Muitas requisições","status":429,"detail":"Muitas pesquisas em pouco tempo. Tente de novo em %d s."}"""
                    .formatted(esperarSegundos));
            return;
        }
        chain.doFilter(request, response);
    }

    private String ip(HttpServletRequest request) {
        if (limite.confiarXForwardedFor()) {
            String encaminhado = request.getHeader("X-Forwarded-For");
            if (encaminhado != null && !encaminhado.isBlank()) return encaminhado.split(",")[0].strip();
        }
        return request.getRemoteAddr();
    }

    /** Balde de fichas de um IP. */
    static final class Balde {
        private double fichas;
        private long atualizadoEm;

        Balde(double fichas, long agora) {
            this.fichas = fichas;
            this.atualizadoEm = agora;
        }

        /** @return 0 se consumiu uma ficha; senão, segundos até haver uma. */
        synchronized long consumir(long agora, LimiteProperties limite) {
            recompor(agora, limite);
            if (fichas >= 1) {
                fichas -= 1;
                return 0;
            }
            double porSegundo = limite.porMinuto() / 60.0;
            return Math.max(1, (long) Math.ceil((1 - fichas) / porSegundo));
        }

        synchronized boolean cheio(long agora, LimiteProperties limite) {
            recompor(agora, limite);
            return fichas >= limite.rajada();
        }

        private void recompor(long agora, LimiteProperties limite) {
            double segundos = (agora - atualizadoEm) / 1e9;
            fichas = Math.min(limite.rajada(), fichas + segundos * limite.porMinuto() / 60.0);
            atualizadoEm = agora;
        }
    }
}
