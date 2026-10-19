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
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite de requisições por IP em /api/** (balde de fichas): cada IP tem até {@code rajada} fichas, que se
 * recompõem a {@code porMinuto} por minuto; sem ficha, a resposta é 429 com Retry-After. Em memória, por
 * instância: suficiente para uma aplicação de portfólio com uma instância.
 *
 * O IP de cada requisição vem de uma de três origens:
 *   1. servidor do site: as páginas chamam a API a partir de um único IP. Com a senha de InternoProperties em
 *      {@value #CABECALHO_INTERNO}, vale o IP do visitante informado em {@value #CABECALHO_VISITANTE}, e cada
 *      visitante tem o próprio balde. Sem esse cabeçalho (consultas compartilhadas, guardadas em cache pelo
 *      site), não há limite. Senha errada: 401.
 *   2. proxy reverso: o cabeçalho de {@link LimiteProperties#cabecalhoIp()}, quando configurado.
 *   3. conexão direta: o IP da conexão.
 * Um cliente comum não consegue escolher o próprio IP: sem a senha, {@value #CABECALHO_VISITANTE} é ignorado.
 * A senha é conferida aqui, sem passar pelo Spring Security, porque o hash de senha dele (bcrypt) custaria
 * dezenas de milissegundos em cada chamada das páginas.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@EnableConfigurationProperties(LimiteProperties.class)
public class LimiteRequisicoesFilter extends OncePerRequestFilter {

    static final String CABECALHO_INTERNO = "X-Nexo-Interno";
    static final String CABECALHO_VISITANTE = "X-Nexo-Visitante";

    private static final int LIMPAR_ACIMA_DE = 10_000;
    private static final int TAMANHO_MAXIMO_IP = 64;

    private final LimiteProperties limite;
    /** SHA-256 da senha interna, ou null sem senha (o cabeçalho interno é sempre recusado). */
    private final byte[] senhaInterna;
    private final ConcurrentHashMap<String, Balde> baldes = new ConcurrentHashMap<>();

    public LimiteRequisicoesFilter(LimiteProperties limite, InternoProperties interno) {
        this.limite = limite;
        this.senhaInterna = interno.senha() == null || interno.senha().isBlank() ? null : sha256(interno.senha());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !limite.habilitado() || !request.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String ip;
        String credencial = request.getHeader(CABECALHO_INTERNO);
        if (credencial != null) {
            if (!internoValido(credencial)) {
                responder(response, HttpStatus.UNAUTHORIZED, """
                        {"title":"Credencial inválida","status":401,"detail":"A credencial interna não confere."}""");
                return;
            }
            ip = cabecalho(request, CABECALHO_VISITANTE);
            if (ip == null) {
                chain.doFilter(request, response);
                return;
            }
        } else {
            ip = limite.cabecalhoIp().isBlank() ? null : cabecalho(request, limite.cabecalhoIp());
            if (ip == null) ip = request.getRemoteAddr();
        }

        long agora = System.nanoTime();
        if (baldes.size() > LIMPAR_ACIMA_DE) baldes.values().removeIf(b -> b.cheio(agora, limite));

        Balde balde = baldes.computeIfAbsent(ip, k -> new Balde(limite.rajada(), agora));
        long esperarSegundos = balde.consumir(agora, limite);
        if (esperarSegundos > 0) {
            response.setHeader("Retry-After", String.valueOf(esperarSegundos));
            responder(response, HttpStatus.TOO_MANY_REQUESTS, """
                    {"title":"Muitas requisições","status":429,"detail":"Muitas pesquisas em pouco tempo. Tente de novo em %d s."}"""
                    .formatted(esperarSegundos));
            return;
        }
        chain.doFilter(request, response);
    }

    private static void responder(HttpServletResponse response, HttpStatus status, String corpo) throws IOException {
        response.setStatus(status.value());
        response.setHeader("Cache-Control", "no-store");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(corpo);
    }

    /** Valor do cabeçalho sem espaços nas pontas, cortado no tamanho de um IP; null se ausente ou vazio. */
    private static String cabecalho(HttpServletRequest request, String nome) {
        String valor = request.getHeader(nome);
        if (valor == null || valor.isBlank()) return null;
        valor = valor.strip();
        return valor.length() > TAMANHO_MAXIMO_IP ? valor.substring(0, TAMANHO_MAXIMO_IP) : valor;
    }

    /** Compara os hashes, em tempo constante, para o tempo de resposta não revelar a senha. */
    private boolean internoValido(String credencial) {
        return senhaInterna != null && MessageDigest.isEqual(senhaInterna, sha256(credencial));
    }

    private static byte[] sha256(String texto) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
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
