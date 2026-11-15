package br.dev.gfmachado.nexopublico.core.model.query;

import java.time.OffsetDateTime;

/** Índice das páginas de detalhe, para o sitemap do site. */
public final class IndexQueries {

    private IndexQueries() {}

    /**
     * @param kind         Caminho das páginas (ex.: "deputados").
     * @param total        Itens listados.
     * @param updatedAt DataLoad mais recente entre os itens.
     */
    public record Kind(String kind, long total, OffsetDateTime updatedAt) {}

    /**
     * @param id           Identificador da URL da página (o da Câmara; nos fornecedores, o do NexoPúblico).
     * @param updatedAt Conclusão da carga que gravou o item por último.
     */
    public record Item(String id, OffsetDateTime updatedAt) {}
}
