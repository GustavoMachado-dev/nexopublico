package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.OffsetDateTime;
import java.util.List;

/** Índice das páginas de detalhe, para o sitemap (rota interna). */
public final class IndiceResponse {

    private IndiceResponse() {}

    /** @param itensPorPagina Tamanho das páginas de /interno/indice/{tipo}. */
    public record Resumo(int itensPorPagina, List<Tipo> tipos) {}

    public record Tipo(String tipo, long total, OffsetDateTime atualizadoEm) {}

    public record Pagina(String tipo, int pagina, List<Item> itens) {}

    public record Item(String id, OffsetDateTime atualizadoEm) {}
}
