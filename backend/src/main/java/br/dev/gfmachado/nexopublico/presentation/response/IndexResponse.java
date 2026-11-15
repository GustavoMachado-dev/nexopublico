package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.OffsetDateTime;
import java.util.List;

/** Índice das páginas de detalhe, para o sitemap (rota interna). */
public final class IndexResponse {

    private IndexResponse() {}

    /** @param itensPorPagina Tamanho das páginas de /interno/indice/{tipo}. */
    public record Summary(int itensPorPagina, List<Kind> tipos) {}

    public record Kind(String tipo, long total, OffsetDateTime atualizadoEm) {}

    public record Page(String tipo, int pagina, List<Item> itens) {}

    public record Item(String id, OffsetDateTime atualizadoEm) {}
}
