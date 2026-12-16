package br.dev.gfmachado.nexopublico.infrastructure.cache;

import br.dev.gfmachado.nexopublico.core.port.EdgeCachePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Purges the whole Cloudflare cache of the site's zone through the API. The site's pages carry an edge max age as
 * long as the data cycle (frontend, NEXO_CACHE_BORDA), so without this purge a page could show the previous load's
 * data until it expires. A failure is only logged: the load already finished, and the pages expire anyway.
 */
@Component
public class CloudflareEdgeCache implements EdgeCachePort {

    private static final Logger log = LoggerFactory.getLogger(CloudflareEdgeCache.class);
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final String ZONES_ENDPOINT = "https://api.cloudflare.com/client/v4/zones/";

    private final EdgeCacheProperties props;
    private final HttpClient http = (HttpClient.newBuilder()
        .connectTimeout(TIMEOUT)
        .build()
    );

    /** Uses the edge settings to decide whether the purge is on. */
    public CloudflareEdgeCache(EdgeCacheProperties props) {
        this.props = props;
    }

    /** Asks Cloudflare to purge everything; logs the outcome without the token. */
    @Override
    public void purge() {
        if (!props.enabled()) {
            return;
        }

        try {
            HttpResponse<Void> reply = http.send(purgeRequest(), HttpResponse.BodyHandlers.discarding());
            if (reply.statusCode() == 200) {
                log.info("Edge cache purged after the data load");
            } else {
                log.warn("Cloudflare refused the cache purge (HTTP {}). Pages expire at their max age.", reply.statusCode());
            }
        } catch (IOException e) {
            log.warn("Cloudflare cache purge failed ({}). Pages expire at their max age.", e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Cloudflare cache purge interrupted. Pages expire at their max age.");
        }
    }

    /** Purge of every file of the zone. */
    private HttpRequest purgeRequest() {
        return HttpRequest.newBuilder(
            URI.create(ZONES_ENDPOINT + props.zone() + "/purge_cache")
        ).timeout(TIMEOUT)
        .header("Authorization", "Bearer " + props.token())
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString("{\"purge_everything\":true}"))
        .build();
    }
}
