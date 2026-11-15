package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record PageResponse<T>(@JsonProperty("itens") List<T> items, @JsonProperty("pagina") int page, @JsonProperty("itensPorPagina") int itemsPerPage, long total, @JsonProperty("totalPaginas") int totalPages) {}
