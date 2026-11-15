package br.dev.gfmachado.nexopublico.core.rule;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Plataforma que pediu um arquivo do site (imagem de prévia, sitemap), pelo User-Agent do robô dela. Os
 * padrões são os que cada plataforma documenta ou usa de forma estável; um User-Agent que não corresponda a
 * nenhum conta como {@link #OTHER}. Um robô pode se apresentar com o User-Agent de outro.
 */
public final class PreviewPlatform {

    public static final String OTHER = "outra";

    private record Default(String platform, Pattern pattern) {}

    // A ordem importa: o WhatsApp se apresenta com "WhatsApp/…" e alguns robôs citam outros no User-Agent.
    private static final List<Default> PATTERNS = List.of(
            new Default("whatsapp", Pattern.compile("whatsapp", Pattern.CASE_INSENSITIVE)),
            new Default("telegram", Pattern.compile("telegrambot", Pattern.CASE_INSENSITIVE)),
            new Default("discord", Pattern.compile("discordbot", Pattern.CASE_INSENSITIVE)),
            new Default("slack", Pattern.compile("slackbot|slack-imgproxy", Pattern.CASE_INSENSITIVE)),
            new Default("linkedin", Pattern.compile("linkedinbot", Pattern.CASE_INSENSITIVE)),
            new Default("x", Pattern.compile("twitterbot", Pattern.CASE_INSENSITIVE)),
            new Default("bluesky", Pattern.compile("bluesky|cardyb", Pattern.CASE_INSENSITIVE)),
            new Default("facebook", Pattern.compile("facebookexternalhit|facebot|meta-externalagent", Pattern.CASE_INSENSITIVE)),
            new Default("google", Pattern.compile("googlebot|google-inspectiontool|googleother", Pattern.CASE_INSENSITIVE)),
            new Default("bing", Pattern.compile("bingbot|bingpreview", Pattern.CASE_INSENSITIVE)));

    /** Códigos possíveis, na ordem de busca, mais {@link #OTHER}. */
    public static final List<String> CODES =
            Stream.concat(PATTERNS.stream().map(Default::platform), Stream.of(OTHER)).toList();

    private PreviewPlatform() {}

    public static String from(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return OTHER;
        return PATTERNS.stream().filter(p -> p.pattern().matcher(userAgent).find()).map(Default::platform)
                .findFirst().orElse(OTHER);
    }
}
