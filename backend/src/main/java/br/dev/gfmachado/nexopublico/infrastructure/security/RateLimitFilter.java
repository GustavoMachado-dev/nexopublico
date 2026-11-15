package br.dev.gfmachado.nexopublico.infrastructure.security;

import br.dev.gfmachado.nexopublico.core.rule.IpAddress;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
import java.util.concurrent.atomic.AtomicLong;

/**
 * Limite de requisições por IP em /api/** (balde de fichas): cada IP tem até {@code rajada} fichas, que se
 * recompõem a {@code porMinuto} por minuto; sem ficha, a resposta é 429 com Retry-After. Em memória, por
 * instância: suficiente para uma aplicação de portfólio com uma instância.
 *
 * O IP de cada requisição vem de uma de três origens:
 *   1. servidor do site: as páginas chamam a API a partir de um único IP. Com a senha de InternalProperties em
 *      {@value #CABECALHO_INTERNO}, vale o IP do visitante informado em {@value #CABECALHO_VISITANTE}, e cada
 *      visitante tem o próprio balde. Sem esse cabeçalho (consultas compartilhadas, guardadas em cache pelo
 *      site), não há limite. Senha errada: 401.
 *   2. proxy reverso: o cabeçalho de {@link RateLimitProperties#cabecalhoIp()}, quando configurado.
 *   3. conexão direta: o IP da conexão.
 * IPv6 conta por prefixo /64 (ver IpAddress). A rota é decidida pelo caminho decodificado (ver
 * RequestPath). Uma senha interna errada gasta uma ficha do IP de origem antes do 401.
 * Um cliente comum não consegue escolher o próprio IP: sem a senha, {@value #CABECALHO_VISITANTE} é ignorado.
 * A senha é conferida aqui, sem passar pelo Spring Security, porque o hash de senha dele (bcrypt) custaria
 * dezenas de milissegundos em cada chamada das páginas.
 *
 * Chave de API pessoal (X-Nexo-Chave, spec C3): o filtro da apresentação que a valida (ApiKeyFilter) roda antes
 * e deixa na requisição o id da chave ({@value #ATRIBUTO_CHAVE}) ou a marca de chave recusada
 * ({@value #ATRIBUTO_CHAVE_RECUSADA}). Com chave válida, o balde é o da chave (chave:id), com o limite próprio dela;
 * o cliente dos limites por cliente (downloads) também passa a ser a chave. Chave recusada: gasta uma ficha do IP
 * de origem e responde 401.
 *
 * A cada hora, o log recebe os totais de requisições e de recusas (ver HourlySummary), sem nenhum IP.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    static final String INTERNAL_HEADER = "X-Nexo-Interno";
    static final String VISITOR_HEADER = "X-Nexo-Visitante";
    /** Atributo da requisição com a chave do cliente (ver IpAddress), para limites por cliente nos casos de uso. */
    public static final String CLIENT_ATTRIBUTE = "nexopublico.cliente";
    /** Id (Long) da chave de API válida, posto pelo filtro que a confere. Mesmo nome em presentation/filtro. */
    static final String KEY_ATTRIBUTE = "nexopublico.chaveApi";
    /** Presente quando a requisição trouxe uma chave de API que não vale. */
    static final String REJECTED_KEY_ATTRIBUTE = "nexopublico.chaveApiRecusada";

    private static final int CLEAN_ABOVE = 10_000;
    private static final int MAX_IP_LENGTH = 64;
    private static final long CLEANUP_INTERVAL_NANOS = 1_000_000_000L;

    private final RateLimitProperties limite;
    /** SHA-256 da senha interna, ou null sem senha (o cabeçalho interno é sempre recusado). */
    private final byte[] internalPassword;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong lastCleanup = new AtomicLong(System.nanoTime());
    private final HourlySummary resumo = new HourlySummary(RateLimitFilter::recordSummary);

    public RateLimitFilter(RateLimitProperties limite, InternalProperties internal) {
        this.limite = limite;
        this.internalPassword = internal.senha() == null || internal.senha().isBlank() ? null : sha256(internal.senha());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !limite.habilitado() || !RequestPath.fromApi(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if (request.getAttribute(REJECTED_KEY_ATTRIBUTE) != null) {
            if (!consume(originIp(request), false, response)) return;
            respond(response, HttpStatus.UNAUTHORIZED, """
                    {"title":"Chave de API inválida","status":401,"detail":"A chave enviada em X-Nexo-Chave não existe ou foi revogada."}""");
            return;
        }
        if (request.getAttribute(KEY_ATTRIBUTE) instanceof Long id) {
            String client = "chave:" + id;
            if (!consume(client, "Esta chave de API", false, limite.porMinutoChave(), limite.rajadaChave(), response)) return;
            request.setAttribute(CLIENT_ATTRIBUTE, client);
            chain.doFilter(request, response);
            return;
        }

        String ip;
        boolean site = false;
        String credential = request.getHeader(INTERNAL_HEADER);
        if (credential != null) {
            if (!validInternal(credential)) {
                // A tentativa gasta uma ficha de quem a fez: adivinhar a senha fica sujeito ao mesmo limite.
                if (!consume(originIp(request), false, response)) return;
                respond(response, HttpStatus.UNAUTHORIZED, """
                        {"title":"Credencial inválida","status":401,"detail":"A credencial interna não confere."}""");
                return;
            }
            ip = header(request, VISITOR_HEADER);
            site = true;
            if (ip == null) {
                chain.doFilter(request, response);
                return;
            }
        } else {
            ip = originIp(request);
        }

        if (!consume(ip, site, response)) return;
        request.setAttribute(CLIENT_ATTRIBUTE, IpAddress.chave(ip));
        chain.doFilter(request, response);
    }

    /** IP de quem fez a requisição: o do proxy reverso, se configurado; senão, o da conexão. */
    private String originIp(HttpServletRequest request) {
        String ip = limite.cabecalhoIp().isBlank() ? null : header(request, limite.cabecalhoIp());
        return ip != null ? ip : request.getRemoteAddr();
    }

    /**
     * Gasta uma ficha do balde do IP; sem ficha, responde 429 e devolve false.
     * @param site Se a requisição veio do servidor do site em nome de um visitante (só para o resumo por hora).
     */
    private boolean consume(String ip, boolean site, HttpServletResponse response) throws IOException {
        return consume(IpAddress.chave(ip), "Este endereço IP", site, limite.porMinuto(), limite.rajada(), response);
    }

    /** Gasta uma ficha do balde {@code chave} com o ritmo e a capacidade dados; sem ficha, responde 429. */
    private boolean consume(String chave, String who, boolean site, int porMinuto, int rajada, HttpServletResponse response)
            throws IOException {
        long now = System.nanoTime();
        clearIfNeeded(now);

        Bucket bucket = buckets.computeIfAbsent(chave, k -> new Bucket(rajada, porMinuto, now));
        long waitSeconds = bucket.consume(now);
        resumo.register(System.currentTimeMillis(), chave, site, waitSeconds > 0);
        if (waitSeconds == 0) return true;
        response.setHeader("Retry-After", String.valueOf(waitSeconds));
        respond(response, HttpStatus.TOO_MANY_REQUESTS, """
                {"title":"Limite de requisições atingido","status":429,"limite":"requisicoes","detail":"%s passou de %d requisições por minuto à API (até %d seguidas). O cabeçalho Retry-After informa quantos segundos esperar."}"""
                .formatted(who, porMinuto, rajada));
        return false;
    }

    private static void recordSummary(HourlySummary.Summary r) {
        log.info("Limite de requisições: hora={} requisicoes_site={} requisicoes_diretas={} enderecos={}{} "
                        + "recusadas_site={} recusadas_diretas={} enderecos_recusados={}",
                r.inicio(), r.requisicoesSite(), r.requisicoesDiretas(), r.enderecos(), r.enderecosCortados() ? "+" : "",
                r.recusadasSite(), r.recusadasDiretas(), r.enderecosRecusados());
    }

    /**
     * Acima de LIMPAR_ACIMA_DE baldes, remove os cheios (IPs que não voltaram). No máximo uma vez por segundo:
     * a remoção percorre o mapa inteiro, e fazê-la a cada requisição seria caro justamente sob muitos IPs.
     */
    private void clearIfNeeded(long now) {
        if (buckets.size() <= CLEAN_ABOVE) return;
        long last = lastCleanup.get();
        if (now - last < CLEANUP_INTERVAL_NANOS || !lastCleanup.compareAndSet(last, now)) return;
        buckets.values().removeIf(b -> b.full(now));
    }

    private static void respond(HttpServletResponse response, HttpStatus status, String body) throws IOException {
        response.setStatus(status.value());
        response.setHeader("Cache-Control", "no-store");
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(body);
    }

    /** Valor do cabeçalho sem espaços nas pontas, cortado no tamanho de um IP; null se ausente ou vazio. */
    private static String header(HttpServletRequest request, String nome) {
        String valor = request.getHeader(nome);
        if (valor == null || valor.isBlank()) return null;
        valor = valor.strip();
        return valor.length() > MAX_IP_LENGTH ? valor.substring(0, MAX_IP_LENGTH) : valor;
    }

    /** Compara os hashes, em tempo constante, para o tempo de resposta não revelar a senha. */
    private boolean validInternal(String credential) {
        return internalPassword != null && MessageDigest.isEqual(internalPassword, sha256(credential));
    }

    private static byte[] sha256(String texto) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Bucket de fichas de um IP ou de uma chave de API. */
    static final class Bucket {
        private final int rajada;
        private final int porMinuto;
        private double tokens;
        private long atualizadoEm;

        Bucket(int rajada, int porMinuto, long now) {
            this.rajada = rajada;
            this.porMinuto = porMinuto;
            this.tokens = rajada;
            this.atualizadoEm = now;
        }

        /** @return 0 se consumiu uma ficha; senão, segundos até haver uma. */
        synchronized long consume(long now) {
            rebuild(now);
            if (tokens >= 1) {
                tokens -= 1;
                return 0;
            }
            double perSecond = porMinuto / 60.0;
            return Math.max(1, (long) Math.ceil((1 - tokens) / perSecond));
        }

        synchronized boolean full(long now) {
            rebuild(now);
            return tokens >= rajada;
        }

        private void rebuild(long now) {
            double seconds = (now - atualizadoEm) / 1e9;
            tokens = Math.min(rajada, tokens + seconds * porMinuto / 60.0);
            atualizadoEm = now;
        }
    }
}
