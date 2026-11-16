package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;

import java.util.List;

/** Detail pages the site lists in the sitemap (the criterion for each kind lives in the adapter). */
public interface IndexQueryPort {

    IndexQueries.Kind kind(IndexKind kind);

    /** Items in id order; {@code page} starts at 1. */
    List<IndexQueries.Item> items(IndexKind kind, int page, int items);
}
