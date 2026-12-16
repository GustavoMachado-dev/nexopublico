package br.dev.gfmachado.nexopublico.infrastructure.cache;

import br.dev.gfmachado.nexopublico.infrastructure.security.RequestPath;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ETag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.DigestUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Applies cache policies to successful synchronous GET responses from the public API.
 * Database downloads supply their own Cache-Control and ETag headers.
 */
@Component
// Revalidations handled by the application also count toward the rate limit.
@Order(Ordered.HIGHEST_PRECEDENCE + 3)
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

        if (!HttpMethod.GET.matches(request.getMethod()) || !RequestPath.fromApi(request)) {
            chain.doFilter(request, response);
            return;
        }

        String path = RequestPath.from(request);
        if (DATABASE_FILE.matcher(path).matches()) {
            chain.doFilter(request, response);
            return;
        }

        ContentCachingResponseWrapper reply = new ContentCachingResponseWrapper(response);
        chain.doFilter(request, reply);
        completeResponse(request, reply, path);
    }

    static String policy(String path) {
        if (path.startsWith("/api/referencias")) {
            return REFERENCES;
        }
        if (path.startsWith("/api/sobre/")) {
            return SITUATION;
        }
        return QUERIES;
    }

    private static void completeResponse(
            HttpServletRequest request, ContentCachingResponseWrapper reply, String path)
            throws IOException {
        if (reply.getStatus() == HttpServletResponse.SC_OK && !reply.isCommitted()) {
            ETag etag = new ETag(DigestUtils.md5DigestAsHex(reply.getContentInputStream()), true);
            reply.setHeader(HttpHeaders.CACHE_CONTROL, policy(path));
            reply.setHeader(HttpHeaders.ETAG, etag.formattedTag());

            if (matchesIfNoneMatch(request, etag)) {
                reply.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
                return;
            }
        }

        reply.copyBodyToResponse();
    }

    private static boolean matchesIfNoneMatch(HttpServletRequest request, ETag etag) {
        Enumeration<String> values = request.getHeaders(HttpHeaders.IF_NONE_MATCH);
        if (values == null || !values.hasMoreElements()) {
            return false;
        }

        String header = String.join(",", Collections.list(values)).strip();
        if ("*".equals(header)) {
            return true;
        }

        List<ETag> candidates = ETag.parse(header);
        return candidates.stream().noneMatch(ETag::isWildcard)
                && candidates.stream().anyMatch(candidate -> candidate.compare(etag, false));
    }
}
