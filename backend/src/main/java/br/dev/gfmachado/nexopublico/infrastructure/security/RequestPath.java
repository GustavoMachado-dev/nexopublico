package br.dev.gfmachado.nexopublico.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.UrlPathHelper;

/**
 * Request path as Spring's routing sees it: decoded and without the content after ';'.
 * getRequestURI() returns the raw path, and /%61pi/... does not start with /api/, although Spring serves it as
 * /api/...; a filter that decided based on the raw path would be bypassed with any encoded letter.
 */
public final class RequestPath {

    private RequestPath() {}

    public static String from(HttpServletRequest request) {
        return UrlPathHelper.defaultInstance.getPathWithinApplication(request);
    }

    public static boolean fromApi(HttpServletRequest request) {
        return from(request).startsWith("/api/");
    }
}
