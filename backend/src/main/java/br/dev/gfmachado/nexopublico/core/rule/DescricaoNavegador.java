package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Descrição curta do navegador e do sistema ("Firefox em Linux"), para a lista de sessões da conta. Só o
 * resultado é gravado; o User-Agent não. Aproximada: um User-Agent desconhecido vira "Navegador desconhecido".
 */
public final class DescricaoNavegador {

    private DescricaoNavegador() {}

    public static String de(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Navegador desconhecido";
        String ua = userAgent.toLowerCase(java.util.Locale.ROOT);
        String navegador = ua.contains("edg/") ? "Edge"
                : ua.contains("opr/") || ua.contains("opera") ? "Opera"
                : ua.contains("firefox/") ? "Firefox"
                : ua.contains("chrome/") || ua.contains("crios/") ? "Chrome"
                : ua.contains("safari/") ? "Safari"
                : "Navegador desconhecido";
        String sistema = ua.contains("android") ? "Android"
                : ua.contains("iphone") || ua.contains("ipad") ? "iOS"
                : ua.contains("windows") ? "Windows"
                : ua.contains("mac os") || ua.contains("macintosh") ? "macOS"
                : ua.contains("linux") ? "Linux"
                : null;
        return sistema == null ? navegador : navegador + " em " + sistema;
    }
}
