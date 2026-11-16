package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.core.model.query.IndexQueries;
import br.dev.gfmachado.nexopublico.core.port.query.IndexQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * One page of the index of a kind, with {@value #ITEMS} items: the sitemap needs all the ids, and the public
 * listings paginate by 50. That is why the index is only exposed under /interno, for the site's server.
 */
@Component
public class ListIndexUsecase implements Usecase<ListIndexUsecase.Input, List<IndexQueries.Item>> {

    public static final int ITEMS = 10_000;

    public record Input(IndexKind kind, int page) {}

    private final IndexQueryPort port;

    public ListIndexUsecase(IndexQueryPort port) {
        this.port = port;
    }

    @Override
    public List<IndexQueries.Item> execute(Input input) {
        return port.items(input.kind(), input.page(), ITEMS);
    }
}
