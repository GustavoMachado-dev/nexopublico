package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * One page of a paginated list in the public API (bounded at 50 items).
 *
 * @param <T> Item type.
 */
public record PageResponse<T>(@JsonProperty("itens") List<T> items, @JsonProperty("pagina") int page, @JsonProperty("itensPorPagina") int itemsPerPage, long total, @JsonProperty("totalPaginas") int totalPages) {}
