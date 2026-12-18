package br.dev.gfmachado.nexopublico.core.rule;

import java.util.regex.Pattern;

/**
 * Whether a User-Agent belongs to automated access (search crawlers, monitors, link previews in messaging
 * apps, command-line tools, headless browsers). Such accesses do not count as a visit. The list is
 * approximate: a bot that presents itself as a regular browser is counted.
 *
 * "bot", "monitor" and "preview" only count as delimited tokens: the word itself, or a name ending in "bot" followed
 * by a version, a separator or a parenthesis (Googlebot/2.1, AdsBot-Google, TelegramBot (like TwitterBot)). As a bare
 * substring, "bot" also matched phone models such as "CUBOT X30".
 */
public final class AutomatedAccess {

    private static final Pattern AUTOMATED = Pattern.compile(
            "\\bbot\\b|bot(?:[/;)-]|\\s*\\(|$)|pingdom|crawl|spider|slurp|archiver|\\bmonitor(?:ing)?\\b|uptime|\\bpreview\\b|uripreview|"
                    + "headless|lighthouse|pagespeed|\\bk6[/-]|jmeter|gatling|locust|autocannon|"
                    + "curl|wget|python|java/|okhttp|go-http|httpclient|axios|node-fetch|undici|postman|insomnia|"
                    + "facebookexternalhit|whatsapp|telegram|slack|discord|embedly|bingpreview|google-inspectiontool",
            Pattern.CASE_INSENSITIVE);

    private AutomatedAccess() {}

    /** A missing User-Agent also counts as automated: browsers always send one. */
    public static boolean is(String userAgent) {
        return userAgent == null || userAgent.isBlank() || AUTOMATED.matcher(userAgent).find();
    }
}
