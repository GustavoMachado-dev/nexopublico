package br.dev.gfmachado.nexopublico.infrastructure.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Request correlation. Every log line written while a request is served carries its id (MDC key
 * {@value #MDC_KEY}), and the response returns it in {@value #HEADER}.
 *
 * The id comes from the caller: Caddy writes it on every request arriving from outside (overwriting whatever the
 * client sent), and the site's server forwards the id of the page it is rendering. One page view can therefore be
 * followed from the proxy through the frontend's JSON log to these lines. A missing or malformed value is replaced by
 * a new UUID: the header only reaches the log after its shape is validated.
 *
 * First filter of the chain, so that the API key check, the request limit, the HTTP cache and Spring Security all log
 * with the id. The MDC is cleared in {@code finally}: request threads are pooled, and a stale id would leak into the
 * next request served by the same thread.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-Id";
    public static final String MDC_KEY = "requestId";

    private static final Pattern VALID = Pattern.compile("[A-Za-z0-9._-]{8,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String incoming = request.getHeader(HEADER);
        String id = incoming != null && VALID.matcher(incoming).matches() ? incoming : UUID.randomUUID().toString();
        response.setHeader(HEADER, id);
        MDC.put(MDC_KEY, id);
        try {
            chain.doFilter(request, response);
        } finally {
            MDC.remove(MDC_KEY);
        }
    }
}
