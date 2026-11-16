package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.OffsetDateTime;

/** Index of the detail pages, for the site's sitemap. */
public final class IndexQueries {

    private IndexQueries() {}

    /**
     * @param kind         Path of the pages (e.g. "deputados").
     * @param total        Items listed.
     * @param updatedAt Most recent data load among the items.
     */
    public record Kind(String kind, long total, OffsetDateTime updatedAt) {}

    /**
     * @param id           Identifier in the page URL (the Chamber's; for suppliers, NexoPúblico's).
     * @param updatedAt Completion of the data load that last wrote the item.
     */
    public record Item(String id, OffsetDateTime updatedAt) {}
}
