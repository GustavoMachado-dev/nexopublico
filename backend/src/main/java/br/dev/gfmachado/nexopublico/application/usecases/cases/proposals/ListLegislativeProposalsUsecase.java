package br.dev.gfmachado.nexopublico.application.usecases.cases.proposals;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeProposalQueryPort;
import org.springframework.stereotype.Component;

/** Search of legislative proposals by text and filters. */
@Component
public class ListLegislativeProposalsUsecase implements Usecase<LegislativeProposalQueries.Filter, Page<LegislativeProposalQueries.Listing>> {

    private final LegislativeProposalQueryPort port;

    /** Uses the legislative proposal queries to read the page. */
    public ListLegislativeProposalsUsecase(LegislativeProposalQueryPort port) {
        this.port = port;
    }

    /** Reads the page of proposals that matches the filter. */
    @Override
    public Page<LegislativeProposalQueries.Listing> execute(LegislativeProposalQueries.Filter entry) {
        return port.list(entry);
    }
}
