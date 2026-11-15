package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.OffsetDateTime;

/** Índice das páginas de detalhe, para o sitemap do site. */
public final class IndexQueries {

    private IndexQueries() {}

    /**
     * @param tipo         Caminho das páginas (ex.: "deputados").
     * @param total        Itens listados.
     * @param atualizadoEm DataLoad mais recente entre os itens.
     */
    public record Kind(String tipo, long total, OffsetDateTime atualizadoEm) {}

    /**
     * @param id           Identificador da URL da página (o da Câmara; nos fornecedores, o do NexoPúblico).
     * @param atualizadoEm Conclusão da carga que gravou o item por último.
     */
    public record Item(String id, OffsetDateTime atualizadoEm) {}
}
