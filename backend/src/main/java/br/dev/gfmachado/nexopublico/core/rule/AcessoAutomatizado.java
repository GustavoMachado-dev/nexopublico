package br.dev.gfmachado.nexopublico.core.rule;

import java.util.regex.Pattern;

/**
 * Se um User-Agent é de acesso automatizado (robôs de busca, monitores, pré-visualização de links em
 * mensageiros, ferramentas de linha de comando, navegadores sem interface). Esses acessos não contam como
 * visita. A lista é aproximada: um robô que se apresente como navegador comum é contado.
 */
public final class AcessoAutomatizado {

    private static final Pattern AUTOMATIZADO = Pattern.compile(
            "bot|crawl|spider|slurp|archiver|monitor|uptime|preview|headless|lighthouse|pagespeed|"
                    + "curl|wget|python|java/|okhttp|go-http|httpclient|axios|node-fetch|undici|postman|insomnia|"
                    + "facebookexternalhit|whatsapp|telegram|slack|discord|embedly|bingpreview|google-inspectiontool",
            Pattern.CASE_INSENSITIVE);

    private AcessoAutomatizado() {}

    /** Sem User-Agent também conta como automatizado: navegadores sempre enviam um. */
    public static boolean eh(String userAgent) {
        return userAgent == null || userAgent.isBlank() || AUTOMATIZADO.matcher(userAgent).find();
    }
}
