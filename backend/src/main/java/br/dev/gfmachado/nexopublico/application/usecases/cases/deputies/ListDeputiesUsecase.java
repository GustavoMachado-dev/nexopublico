package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/** List of deputies of a legislative term, filtered, sorted and paginated, with the metrics. */
@Component
public class ListDeputiesUsecase implements Usecase<DeputyQueries.Filter, Page<DeputyQueries.Listing>> {

    private final DeputyQueryPort port;

    /** Uses the deputy queries to read the page. */
    public ListDeputiesUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    /** Reads the page of deputies that matches the filter. */
    @Override
    public Page<DeputyQueries.Listing> execute(DeputyQueries.Filter entry) {
        return port.list(entry);
    }
}
