package br.dev.gfmachado.nexopublico.core.rule;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Plataforma que pediu um arquivo do site (imagem de prévia, sitemap), pelo User-Agent do robô dela. Os
 * padrões são os que cada plataforma documenta ou usa de forma estável; um User-Agent que não corresponda a
 * nenhum conta como {@link #OUTRA}. Um robô pode se apresentar com o User-Agent de outro.
 */
public final class PreviewPlatform {

    public static final String OUTRA = "outra";

    private record Default(String plataforma, Pattern padrao) {}

    // A ordem importa: o WhatsApp se apresenta com "WhatsApp/…" e alguns robôs citam outros no User-Agent.
    private static final List<Default> PADROES = List.of(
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

    /** Códigos possíveis, na ordem de busca, mais {@link #OUTRA}. */
    public static final List<String> CODIGOS =
            Stream.concat(PADROES.stream().map(Default::plataforma), Stream.of(OUTRA)).toList();

    private PreviewPlatform() {}

    public static String de(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return OUTRA;
        return PADROES.stream().filter(p -> p.padrao().matcher(userAgent).find()).map(Default::plataforma)
                .findFirst().orElse(OUTRA);
    }
}
