package br.dev.gfmachado.nexopublico.infrastructure.seguranca;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.util.UrlPathHelper;

/**
 * Caminho da requisição como o roteamento do Spring o vê: decodificado e sem conteúdo após ';'.
 * getRequestURI() devolve o caminho cru, e /%61pi/... não começa com /api/, embora o Spring o atenda como
 * /api/...; um filtro que decidisse pelo caminho cru seria contornado com qualquer letra codificada.
 */
public final class CaminhoRequisicao {

    private CaminhoRequisicao() {}

    public static String de(HttpServletRequest request) {
        return UrlPathHelper.defaultInstance.getPathWithinApplication(request);
    }

    public static boolean daApi(HttpServletRequest request) {
        return de(request).startsWith("/api/");
    }
}
