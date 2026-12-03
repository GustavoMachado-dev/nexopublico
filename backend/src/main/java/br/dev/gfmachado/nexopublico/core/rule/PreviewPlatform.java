package br.dev.gfmachado.nexopublico.core.rule;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Platform that requested a site file (preview image, sitemap), identified by its bot's User-Agent. The
 * patterns are the ones each platform documents or uses consistently; a User-Agent that matches none counts
 * as {@link #OTHER}. A bot may present itself with another bot's User-Agent.
 */
public final class PreviewPlatform {

    public static final String OTHER = "outra";

    private record Default(String platform, Pattern pattern) {}

    /** Order matters: WhatsApp presents itself as "WhatsApp/…" and some bots mention others in their User-Agent. */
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

    /** Possible codes, in search order, plus {@link #OTHER}. */
    public static final List<String> CODES = Stream.concat(
        PATTERNS.stream()
        .map(Default::platform),
        Stream.of(OTHER)
    )
    .toList();

    private PreviewPlatform() {}

    /** Platform of the first pattern the User-Agent matches, or {@link #OTHER}. */
    public static String from(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return OTHER;

        return PATTERNS.stream()
            .filter(p -> p.pattern().matcher(userAgent).find())
            .map(Default::platform)
            .findFirst()
        .orElse(OTHER);
    }
}
