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
 * Per-IP rate limit on /api/** (token bucket): each IP has up to {@code rajada} tokens, which refill at
 * {@code porMinuto} per minute; without a token, the response is 429 with Retry-After. In memory, per
 * instance: enough for a portfolio application with a single instance.
 *
 * The IP of each request comes from one of three sources:
 *   1. the site's server: the pages call the API from a single IP. With the InternalProperties password in
 *      {@value #INTERNAL_HEADER}, the visitor IP reported in {@value #VISITOR_HEADER} applies, and each
 *      visitor has their own bucket. Without that header (shared queries, cached by the site), there is no
 *      limit. Wrong password: 401.
 *   2. reverse proxy: the header from {@link RateLimitProperties#ipHeader()}, when configured.
 *   3. direct connection: the connection IP.
 * IPv6 counts per /64 prefix (see IpAddress). The route is decided by the decoded path (see
 * RequestPath). A wrong internal password spends a token from the origin IP before the 401.
 * A regular client cannot choose its own IP: without the password, {@value #VISITOR_HEADER} is ignored.
 * The password is checked here, without going through Spring Security: the API routes are public there. As in
 * Sha256PasswordEncoder (the /interno and /admin users), it is a SHA-256 compared in constant time, never a slow hash.
 *
 * Personal API key (X-Nexo-Chave, spec C3): the presentation filter that validates it (ApiKeyFilter) runs first
 * and leaves on the request the key id ({@value #KEY_ATTRIBUTE}) or the rejected-key marker
 * ({@value #REJECTED_KEY_ATTRIBUTE}). With a valid key, the bucket is the key's (chave:id), with its own limit;
 * the client for per-client limits (downloads) also becomes the key. Rejected key: spends a token from the
 * origin IP and responds 401.
 *
 * Every hour, the log receives the request and rejection totals (see HourlySummary), without any IP.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
@EnableConfigurationProperties(RateLimitProperties.class)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    static final String INTERNAL_HEADER = "X-Nexo-Interno";
    static final String VISITOR_HEADER = "X-Nexo-Visitante";
    /** Request attribute with the client key (see IpAddress), for per-client limits in the use cases. */
    public static final String CLIENT_ATTRIBUTE = "nexopublico.cliente";
    /** Id (Long) of the valid API key, set by the filter that checks it. Same name in presentation/filtro. */
    static final String KEY_ATTRIBUTE = "nexopublico.chaveApi";
    /** Present when the request carried an invalid API key. */
    static final String REJECTED_KEY_ATTRIBUTE = "nexopublico.chaveApiRecusada";

    private static final int CLEAN_ABOVE = 10_000;
    private static final int MAX_IP_LENGTH = 64;
    private static final long CLEANUP_INTERVAL_NANOS = 1_000_000_000L;

    private final RateLimitProperties limit;
    /** SHA-256 of the internal password, or null without a password (the internal header is always rejected). */
    private final byte[] internalPassword;
    private final ConcurrentHashMap<String, Bucket> buckets = new ConcurrentHashMap<>();
    private final AtomicLong lastCleanup = new AtomicLong(System.nanoTime());
    private final HourlySummary summary = new HourlySummary(RateLimitFilter::recordSummary);

    public RateLimitFilter(RateLimitProperties limit, InternalProperties internal) {
        this.limit = limit;
        this.internalPassword = internal.password() == null || internal.password().isBlank() ? null : sha256(internal.password());
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !limit.enabled() || !RequestPath.fromApi(request);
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
            if (!consume(client, "Esta chave de API", false, limit.perMinuteKey(), limit.keyBurst(), response)) return;
            request.setAttribute(CLIENT_ATTRIBUTE, client);
            chain.doFilter(request, response);
            return;
        }

        String ip;
        boolean site = false;
        String credential = request.getHeader(INTERNAL_HEADER);
        if (credential != null) {
            if (!validInternal(credential)) {
                // The attempt spends a token from whoever made it: guessing the password is subject to the same limit.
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
        request.setAttribute(CLIENT_ATTRIBUTE, IpAddress.key(ip));
        chain.doFilter(request, response);
    }

    /** IP of the requester: the one from the reverse proxy, if configured; otherwise, the connection's. */
    private String originIp(HttpServletRequest request) {
        String ip = limit.ipHeader().isBlank() ? null : header(request, limit.ipHeader());
        return ip != null ? ip : request.getRemoteAddr();
    }

    /**
     * Spends a token from the IP's bucket; without a token, responds 429 and returns false.
     * @param site Whether the request came from the site's server on behalf of a visitor (only for the hourly summary).
     */
    private boolean consume(String ip, boolean site, HttpServletResponse response) throws IOException {
        return consume(IpAddress.key(ip), "Este endereço IP", site, limit.perMinute(), limit.burst(), response);
    }

    /** Spends a token from bucket {@code key} with the given rate and capacity; without a token, responds 429. */
    private boolean consume(String key, String who, boolean site, int perMinute, int burst, HttpServletResponse response)
            throws IOException {
        long now = System.nanoTime();
        clearIfNeeded(now);

        Bucket bucket = buckets.computeIfAbsent(key, k -> new Bucket(burst, perMinute, now));
        long waitSeconds = bucket.consume(now);
        summary.register(System.currentTimeMillis(), key, site, waitSeconds > 0);
        if (waitSeconds == 0) return true;
        response.setHeader("Retry-After", String.valueOf(waitSeconds));
        respond(response, HttpStatus.TOO_MANY_REQUESTS, """
                {"title":"Limite de requisições atingido","status":429,"limite":"requisicoes","detail":"%s passou de %d requisições por minuto à API (até %d seguidas). O cabeçalho Retry-After informa quantos segundos esperar."}"""
                .formatted(who, perMinute, burst));
        return false;
    }

    private static void recordSummary(HourlySummary.Summary r) {
        log.info("Rate limit: hora={} requisicoes_site={} requisicoes_diretas={} enderecos={}{} "
                        + "recusadas_site={} recusadas_diretas={} enderecos_recusados={}",
                r.start(), r.siteRequests(), r.directRequests(), r.addresses(), r.truncatedAddresses() ? "+" : "",
                r.rejectedSite(), r.rejectedDirect(), r.rejectedAddresses());
    }

    /**
     * Above CLEAN_ABOVE buckets, removes the full ones (IPs that did not come back). At most once per second:
     * the removal walks the whole map, and doing it on every request would be costly precisely under many IPs.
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

    /** Header value stripped of surrounding spaces, truncated to the length of an IP; null if absent or empty. */
    private static String header(HttpServletRequest request, String name) {
        String value = request.getHeader(name);
        if (value == null || value.isBlank()) return null;
        value = value.strip();
        return value.length() > MAX_IP_LENGTH ? value.substring(0, MAX_IP_LENGTH) : value;
    }

    /** Compares the hashes in constant time, so the response time does not reveal the password. */
    private boolean validInternal(String credential) {
        return internalPassword != null && MessageDigest.isEqual(internalPassword, sha256(credential));
    }

    private static byte[] sha256(String text) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Token bucket of an IP or of an API key. */
    static final class Bucket {
        private final int burst;
        private final int perMinute;
        private double tokens;
        private long updatedAt;

        Bucket(int burst, int perMinute, long now) {
            this.burst = burst;
            this.perMinute = perMinute;
            this.tokens = burst;
            this.updatedAt = now;
        }

        /** @return 0 if a token was consumed; otherwise, seconds until one is available. */
        synchronized long consume(long now) {
            rebuild(now);
            if (tokens >= 1) {
                tokens -= 1;
                return 0;
            }
            double perSecond = perMinute / 60.0;
            return Math.max(1, (long) Math.ceil((1 - tokens) / perSecond));
        }

        synchronized boolean full(long now) {
            rebuild(now);
            return tokens >= burst;
        }

        private void rebuild(long now) {
            double seconds = (now - updatedAt) / 1e9;
            tokens = Math.min(burst, tokens + seconds * perMinute / 60.0);
            updatedAt = now;
        }
    }
}
