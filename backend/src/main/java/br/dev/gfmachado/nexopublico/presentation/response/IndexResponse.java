package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;

/** Index of the detail pages, for the sitemap (internal route). */
public final class IndexResponse {

    private IndexResponse() {}

    /** @param itemsPerPage Size of the pages of /interno/indice/{tipo}. */
    public record Summary(@JsonProperty("itensPorPagina") int itemsPerPage, @JsonProperty("tipos") List<Kind> kinds) {}

    public record Kind(@JsonProperty("tipo") String kind, long total, @JsonProperty("atualizadoEm") OffsetDateTime updatedAt) {}

    public record Page(@JsonProperty("tipo") String kind, @JsonProperty("pagina") int page, @JsonProperty("itens") List<Item> items) {}

    public record Item(String id, @JsonProperty("atualizadoEm") OffsetDateTime updatedAt) {}
}
