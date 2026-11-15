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
 * Cache HTTP de /api/**. Os dados são públicos e só mudam nas cargas, então um 200 de GET pode ser guardado
 * por qualquer cache (navegador, proxy, CDN) por pouco tempo. O ETag permite revalidar depois disso: se o
 * corpo não mudou, a resposta é 304 sem corpo.
 *
 * Todo o resto é no-store: erros, 202 ("pedido à Câmara", que muda em segundos), 429 e /admin/**. Por isso
 * o cabeçalho padrão do Spring Security fica desligado em SecurityConfig, e a decisão é toda daqui.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 2) // logo depois do limite de requisições: o 304 também gasta ficha
public class CacheHttpFilter extends OncePerRequestFilter {

    static final String DO_NOT_STORE = "no-store";
    /** Referências dos filtros: mudam no máximo uma vez por carga. */
    static final String REFERENCES = "public, max-age=600, stale-while-revalidate=3600";
    /** Situação das cargas: muda enquanto uma carga roda. */
    static final String SITUATION = "public, max-age=60";
    static final String QUERIES = "public, max-age=120, stale-while-revalidate=600";
    static final Pattern DATABASE_FILE = Pattern.compile("/api/dados/[^/]+/[^/]+\\.csv\\.gz");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        // Padrão antes da cadeia: um erro enviado com sendError compromete a resposta e não passa mais por aqui.
        response.setHeader(HttpHeaders.CACHE_CONTROL, DO_NOT_STORE);
        // Arquivos da base: o controller define ETag (o SHA-256) e Cache-Control; guardar o corpo para calcular um
        // ETag carregaria dezenas de MB em memória por download.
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

        // Fraco: a compressão do servidor muda os bytes, mas não o conteúdo.
        String etag = "W/\"" + DigestUtils.md5DigestAsHex(reply.getContentAsByteArray()) + "\"";
        reply.setHeader(HttpHeaders.CACHE_CONTROL, policy(RequestPath.from(request)));
        reply.setHeader(HttpHeaders.ETAG, etag);
        if (corresponds(request.getHeader(HttpHeaders.IF_NONE_MATCH), etag)) {
            reply.setStatus(HttpServletResponse.SC_NOT_MODIFIED);
            return; // o corpo guardado é descartado
        }
        reply.copyBodyToResponse();
    }

    static String policy(String caminho) {
        if (caminho.startsWith("/api/referencias")) return REFERENCES;
        if (caminho.startsWith("/api/sobre/")) return SITUATION;
        return QUERIES;
    }

    /** If-None-Match compara ETags de forma fraca (RFC 9110, 13.1.2): ignora o prefixo W/. */
    private static boolean corresponds(String ifNoneMatch, String etag) {
        if (ifNoneMatch == null) return false;
        String valor = etag.substring(2);
        return Arrays.stream(ifNoneMatch.split(","))
                .map(String::strip)
                .anyMatch(t -> t.equals("*") || t.equals(valor) || t.equals(etag));
    }
}
