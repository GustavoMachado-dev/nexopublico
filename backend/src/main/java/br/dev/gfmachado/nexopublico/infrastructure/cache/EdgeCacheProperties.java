package br.dev.gfmachado.nexopublico.infrastructure.cache;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.Name;

import java.util.regex.Pattern;

/**
 * Purge of the Cloudflare cache at the end of each data load (prefix "nexopublico.borda").
 *
 * @param zone Zone ID of the site's domain in Cloudflare (32 hexadecimal characters). Without zone and token, the
 *             purge is off.
 * @param token API token with only the "Zone > Cache Purge" permission on that zone.
 */
@ConfigurationProperties("nexopublico.borda")
public record EdgeCacheProperties(@Name("zona") String zone, @Name("token") String token) {

    /** Format of a Cloudflare zone ID; the value goes into the API path. */
    private static final Pattern ZONE_ID = Pattern.compile("[0-9a-f]{32}");

    /** Whether the purge is configured: a valid zone ID and a token. */
    public boolean enabled() {
        return zone != null && ZONE_ID.matcher(zone).matches() && token != null && !token.isBlank();
    }
}
