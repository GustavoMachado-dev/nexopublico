package br.dev.gfmachado.nexopublico.core.rule;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Origin de uma visita: o nome do host do cabeçalho Referer da primeira página do dia, em minúsculas, sem
 * "www." e sem porta. O servidor do site só envia o Referer quando ele aponta para outro site.
 *
 * Devolve {@link #DIRECT} quando não há Referer, quando ele não é http(s) (ex.: android-app://), quando o host
 * é um IP literal ou quando não tem o formato de um nome de domínio. O Referer vem do cliente: falta com
 * frequência (aplicativos de mensagem, configurações de privacidade) e pode ser falsificado.
 */
public final class VisitOrigin {

    /** Direta ou desconhecida: sem Referer utilizável. */
    public static final String DIRECT = "";
    /** Reservado às origens somadas ("outras"); nenhum host normalizado é igual a ele. */
    public static final String OTHERS = "*";

    private static final int MAX_SIZE = 253;
    private static final Pattern DOMAIN = Pattern.compile(
            "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?");

    private VisitOrigin() {}

    public static String from(String referer) {
        if (referer == null || referer.isBlank()) return DIRECT;
        String host;
        try {
            URI uri = new URI(referer.strip());
            String schema = uri.getScheme();
            if (schema == null || !(schema.equalsIgnoreCase("http") || schema.equalsIgnoreCase("https"))) return DIRECT;
            host = uri.getHost();
        } catch (URISyntaxException e) {
            return DIRECT;
        }
        if (host == null) return DIRECT;
        host = host.toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.startsWith("www.")) host = host.substring(4);
        return host.length() <= MAX_SIZE && DOMAIN.matcher(host).matches() ? host : DIRECT;
    }
}
