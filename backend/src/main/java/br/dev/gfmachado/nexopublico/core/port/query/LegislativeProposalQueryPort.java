package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;

import java.util.Optional;

/** Read port of the legislative proposals: list with search and filters, and detail with proceedings. */
public interface LegislativeProposalQueryPort {

    Page<LegislativeProposalQueries.Listing> list(LegislativeProposalQueries.Filter filter);

    Optional<LegislativeProposalQueries.Detail> detail(int id);
}
