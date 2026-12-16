package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.references.ListIndexUsecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;
import br.dev.gfmachado.nexopublico.presentation.response.IndexResponse;

import java.util.List;

/** HTTP conversions of the sitemap index (kinds summary and pages of ids). */
public final class IndexMapper {

    /** Static helpers only; the class is not instantiated. */
    private IndexMapper() {}

    /** Summary of the index: the fixed page size (ListIndexUsecase.ITEMS) and each kind with its total and last update. */
    public static IndexResponse.Summary summary(List<IndexQueries.Kind> kinds) {
        return new IndexResponse.Summary(
            ListIndexUsecase.ITEMS,
            kinds
                .stream()
                .map(
                    t -> new IndexResponse.Kind(
                        t.kind(),
                        t.total(),
                        t.updatedAt()
                    )
                )
                .toList()
        );
    }

    /** One page of ids of a kind; the kind is identified in the response by its path. */
    public static IndexResponse.Page page(IndexKind kind, int page, List<IndexQueries.Item> items) {
        return new IndexResponse.Page(
            kind.path(),
            page,
            items
                .stream()
                .map(
                    i -> new IndexResponse.Item(
                        i.id(),
                        i.updatedAt()
                    )
                )
                .toList()
        );
    }
}
