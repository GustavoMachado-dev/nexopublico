package br.dev.gfmachado.nexopublico.infrastructure.cache;

import br.dev.gfmachado.nexopublico.infrastructure.security.RequestPath;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.util.Arrays;
import java.util.regex.Pattern;

/**
 * Applies cache policies to successful synchronous GET responses from the public API.
 * Database downloads supply their own Cache-Control and ETag headers.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2) // right after the rate limit: a 304 also spends a token
public class CacheHttpFilter extends OncePerRequestFilter {
    static final String DO_NOT_STORE = "no-store";
    static final String REFERENCES = "public, max-age=600, stale-while-revalidate=3600";
    static final String SITUATION = "public, max-age=60";
    static final String QUERIES = "public, max-age=120, stale-while-revalidate=600";

    static final Pattern DATABASE_FILE = Pattern.compile("/api/dados/[^/]+/[^/]+\\.csv\\.gz");

    @Override
    protected void doFilterInternal( HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // Set the default before downstream code can commit the response.
        response.setHeader(HttpHeaders.CACHE_CONTROL, DO_NOT_STORE);
        // Database files: the controller sets ETag (the SHA-256) and Cache-Control; buffering the body to compute an
        // ETag would load tens of MB into memory per download.
        if (!HttpMethod.GET.matches(request.getMethod()) || !RequestPath.fromApi(request)
                || DATABASE_FILE.matcher(RequestPath.from(request)).matches()) {
            chain.doFilter(request, response);
            return;
        }

        ContentCachingResponseWrapper reply = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, reply);

        if (reply.getStatus() != HttpServletResponse.SC_OK) {
            reply.copyBodyToResponse();
            return;
        }

        // Weak: server compression changes the bytes, but not the content.
        String etag = "W/\"" + DigestUtils.md5DigestAsHex(reply.getContentAsByteArray()) + "\"";
        reply.setHeader(HttpHeaders.CACHE_CONTROL, policy(RequestPath.from(request)));
        reply.setHeader(HttpHeaders.ETAG, etag);
        if (corresponds(request.getHeader(HttpHeaders.IF_NONE_MATCH), etag)) {
            reply.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
            return; // the buffered body is discarded
        }
        reply.copyBodyToResponse();
    }

    static String policy(String path) {
        if (path.startsWith("/api/referencias")) return REFERENCES;
        if (path.startsWith("/api/sobre/")) return SITUATION;
        return QUERIES;
    }

    /** If-None-Match compares ETags weakly (RFC 9110, 13.1.2): ignores the W/ prefix. */
    private static boolean corresponds(String ifNoneMatch, String etag) {
        if (ifNoneMatch == null) return false;
        String value = etag.substring(2);
        return Arrays.stream(ifNoneMatch.split(","))
                .map(String::strip)
                .anyMatch(t -> t.equals("*") || t.equals(value) || t.equals(etag));
    }
}