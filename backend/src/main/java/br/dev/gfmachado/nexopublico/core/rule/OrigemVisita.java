package br.dev.gfmachado.nexopublico.core.rule;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Origem de uma visita: o nome do host do cabeçalho Referer da primeira página do dia, em minúsculas, sem
 * "www." e sem porta. O servidor do site só envia o Referer quando ele aponta para outro site.
 *
 * Devolve {@link #DIRETA} quando não há Referer, quando ele não é http(s) (ex.: android-app://), quando o host
 * é um IP literal ou quando não tem o formato de um nome de domínio. O Referer vem do cliente: falta com
 * frequência (aplicativos de mensagem, configurações de privacidade) e pode ser falsificado.
 */
public final class OrigemVisita {

    /** Direta ou desconhecida: sem Referer utilizável. */
    public static final String DIRETA = "";
    /** Reservado às origens somadas ("outras"); nenhum host normalizado é igual a ele. */
    public static final String OUTRAS = "*";

    private static final int TAMANHO_MAXIMO = 253;
    private static final Pattern DOMINIO = Pattern.compile(
            "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?");

    private OrigemVisita() {}

    public static String de(String referer) {
        if (referer == null || referer.isBlank()) return DIRETA;
        String host;
        try {
            URI uri = new URI(referer.strip());
            String esquema = uri.getScheme();
            if (esquema == null || !(esquema.equalsIgnoreCase("http") || esquema.equalsIgnoreCase("https"))) return DIRETA;
            host = uri.getHost();
        } catch (URISyntaxException e) {
            return DIRETA;
        }
        if (host == null) return DIRETA;
        host = host.toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.startsWith("www.")) host = host.substring(4);
        return host.length() <= TAMANHO_MAXIMO && DOMINIO.matcher(host).matches() ? host : DIRETA;
    }
}
