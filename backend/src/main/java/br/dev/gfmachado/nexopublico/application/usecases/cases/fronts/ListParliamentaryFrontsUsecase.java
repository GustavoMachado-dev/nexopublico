package br.dev.gfmachado.nexopublico.application.usecases.cases.fronts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ParliamentaryFrontQueryPort;
import org.springframework.stereotype.Component;

/** ParliamentaryFronts parlamentares da legislatura. */
@Component
public class ListParliamentaryFrontsUsecase implements Usecase<ParliamentaryFrontQueries.Filter, Page<ParliamentaryFrontQueries.Listing>> {

    private final ParliamentaryFrontQueryPort port;

    public ListParliamentaryFrontsUsecase(ParliamentaryFrontQueryPort port) {
        this.port = port;
    }

    @Override
    public Page<ParliamentaryFrontQueries.Listing> execute(ParliamentaryFrontQueries.Filter entry) {
        return port.list(entry);
    }
}
