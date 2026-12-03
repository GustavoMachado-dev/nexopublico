package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Locale;

/**
 * Short description of the browser and operating system ("Firefox em Linux"), for the account's session list.
 * Only the result is persisted, not the User-Agent. Approximate: an unknown User-Agent becomes
 * "Navegador desconhecido".
 */
public final class BrowserDescription {

    private BrowserDescription() {}

    /** "Browser em System", or only the browser when the system is not recognized. */
    public static String from(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return "Navegador desconhecido";

        String ua = userAgent.toLowerCase(Locale.ROOT);

        /** Browser, in an order that avoids false matches: Edge and Opera also send "chrome/", Chrome also sends "safari/". */
        String browser = ua.contains("edg/") ? "Edge"
                : ua.contains("opr/") || ua.contains("opera") ? "Opera"
                : ua.contains("firefox/") ? "Firefox"
                : ua.contains("chrome/") || ua.contains("crios/") ? "Chrome"
                : ua.contains("safari/") ? "Safari"
                : "Navegador desconhecido";

        /** System: Android before Linux (its User-Agent also says "linux"), iPhone/iPad before macOS ("like Mac OS X"). */
        String system = ua.contains("android") ? "Android"
                : ua.contains("iphone") || ua.contains("ipad") ? "iOS"
                : ua.contains("windows") ? "Windows"
                : ua.contains("mac os") || ua.contains("macintosh") ? "macOS"
                : ua.contains("linux") ? "Linux"
                : null;

        return system == null ? browser : browser + " em " + system;
    }
}
