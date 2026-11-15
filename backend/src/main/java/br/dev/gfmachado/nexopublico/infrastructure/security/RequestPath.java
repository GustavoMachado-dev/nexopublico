package br.dev.gfmachado.nexopublico.infrastructure.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.UrlPathHelper;

/**
 * Caminho da requisição como o roteamento do Spring o vê: decodificado e sem conteúdo após ';'.
 * getRequestURI() devolve o caminho cru, e /%61pi/... não começa com /api/, embora o Spring o atenda como
 * /api/...; um filtro que decidisse pelo caminho cru seria contornado com qualquer letra codificada.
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
