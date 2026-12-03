package br.dev.gfmachado.nexopublico.core.rule;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Origin of a visit: the host name from the Referer header of the day's first page, in lowercase, without
 * "www." and without port. The site server only sends the Referer when it points to another site.
 *
 * Returns {@link #DIRECT} when there is no Referer, when it is not http(s) (e.g. android-app://), when the host
 * is an IP literal or when it does not have the format of a domain name. The Referer comes from the client: it is
 * often missing (messaging apps, privacy settings) and can be forged.
 */
public final class VisitOrigin {

    /** Direct or unknown: no usable Referer. */
    public static final String DIRECT = "";
    /** Reserved for the summed origins ("others"); no normalized host equals it. */
    public static final String OTHERS = "*";

    private static final int MAX_SIZE = 253;
    private static final Pattern DOMAIN = Pattern.compile(
            "(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z](?:[a-z0-9-]{0,61}[a-z0-9])?");

    private VisitOrigin() {}

    /** Normalized host of the Referer, or {@link #DIRECT}. */
    public static String from(String referer) {
        if (referer == null || referer.isBlank()) return DIRECT;

        /** Host of an http(s) URI; any other scheme or an invalid URI counts as direct. */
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

        /** Lowercase, without the trailing dot and without "www.". */
        host = host.toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if (host.startsWith("www.")) host = host.substring(4);

        /** Only a domain name counts: an IP literal or anything else is direct. */
        return host.length() <= MAX_SIZE && DOMAIN.matcher(host).matches() ? host : DIRECT;
    }
}
