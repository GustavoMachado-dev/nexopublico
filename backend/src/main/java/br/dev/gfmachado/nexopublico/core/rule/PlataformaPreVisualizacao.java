package br.dev.gfmachado.nexopublico.core.rule;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Plataforma que pediu um arquivo do site (imagem de prévia, sitemap), pelo User-Agent do robô dela. Os
 * padrões são os que cada plataforma documenta ou usa de forma estável; um User-Agent que não corresponda a
 * nenhum conta como {@link #OUTRA}. Um robô pode se apresentar com o User-Agent de outro.
 */
public final class PlataformaPreVisualizacao {

    public static final String OUTRA = "outra";

    private record Padrao(String plataforma, Pattern padrao) {}

    // A ordem importa: o WhatsApp se apresenta com "WhatsApp/…" e alguns robôs citam outros no User-Agent.
    private static final List<Padrao> PADROES = List.of(
            new Padrao("whatsapp", Pattern.compile("whatsapp", Pattern.CASE_INSENSITIVE)),
            new Padrao("telegram", Pattern.compile("telegrambot", Pattern.CASE_INSENSITIVE)),
            new Padrao("discord", Pattern.compile("discordbot", Pattern.CASE_INSENSITIVE)),
            new Padrao("slack", Pattern.compile("slackbot|slack-imgproxy", Pattern.CASE_INSENSITIVE)),
            new Padrao("linkedin", Pattern.compile("linkedinbot", Pattern.CASE_INSENSITIVE)),
            new Padrao("x", Pattern.compile("twitterbot", Pattern.CASE_INSENSITIVE)),
            new Padrao("bluesky", Pattern.compile("bluesky|cardyb", Pattern.CASE_INSENSITIVE)),
            new Padrao("facebook", Pattern.compile("facebookexternalhit|facebot|meta-externalagent", Pattern.CASE_INSENSITIVE)),
            new Padrao("google", Pattern.compile("googlebot|google-inspectiontool|googleother", Pattern.CASE_INSENSITIVE)),
            new Padrao("bing", Pattern.compile("bingbot|bingpreview", Pattern.CASE_INSENSITIVE)));

    /** Códigos possíveis, na ordem de busca, mais {@link #OUTRA}. */
    public static final List<String> CODIGOS =
            Stream.concat(PADROES.stream().map(Padrao::plataforma), Stream.of(OUTRA)).toList();

    private PlataformaPreVisualizacao() {}

    public static String de(String userAgent) {
        if (userAgent == null || userAgent.isBlank()) return OUTRA;
        return PADROES.stream().filter(p -> p.padrao().matcher(userAgent).find()).map(Padrao::plataforma)
                .findFirst().orElse(OUTRA);
    }
}
