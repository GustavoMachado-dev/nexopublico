package br.dev.gfmachado.nexopublico.core.port;

/**
 * Pages kept by the CDN in front of the site (Cloudflare). The public pages only change with the data loads, so
 * the CDN may keep them until the next one; after each load or export repair that wrote data, everything it keeps
 * is purged.
 */
public interface EdgeCachePort {

    /** Purges every page cached at the edge. Does nothing when the purge is not configured, and never throws. */
    void purge();
}
