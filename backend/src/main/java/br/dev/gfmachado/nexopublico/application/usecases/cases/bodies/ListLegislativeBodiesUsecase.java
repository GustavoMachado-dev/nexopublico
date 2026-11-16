package br.dev.gfmachado.nexopublico.application.usecases.cases.bodies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeBodyQueryPort;
import org.springframework.stereotype.Component;

/** Legislative bodies (committees etc.), filtered and paginated. */
@Component
public class ListLegislativeBodiesUsecase implements Usecase<LegislativeBodyQueries.Filter, Page<LegislativeBodyQueries.Listing>> {

    private final LegislativeBodyQueryPort port;

    public ListLegislativeBodiesUsecase(LegislativeBodyQueryPort port) {
        this.port = port;
    }

    @Override
    public Page<LegislativeBodyQueries.Listing> execute(LegislativeBodyQueries.Filter entry) {
        return port.list(entry);
    }
}
