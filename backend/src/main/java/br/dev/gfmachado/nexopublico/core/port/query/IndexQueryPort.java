package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;

import java.util.List;

/** Páginas de detalhe que o site lista no sitemap (critério de cada tipo no adapter). */
public interface IndexQueryPort {

    IndexQueries.Kind kind(IndexKind kind);

    /** Itens em ordem de id; {@code pagina} começa em 1. */
    List<IndexQueries.Item> items(IndexKind kind, int page, int items);
}
