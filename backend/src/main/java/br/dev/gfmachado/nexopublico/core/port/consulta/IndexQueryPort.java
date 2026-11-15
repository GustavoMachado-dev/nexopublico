package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.consulta.IndexQueries;

import java.util.List;

/** Páginas de detalhe que o site lista no sitemap (critério de cada tipo no adapter). */
public interface IndexQueryPort {

    IndexQueries.Kind tipo(IndexKind tipo);

    /** Itens em ordem de id; {@code pagina} começa em 1. */
    List<IndexQueries.Item> itens(IndexKind tipo, int pagina, int itens);
}
