package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;

import java.util.Optional;

/** Read port of the voting events: list with filters and detail with votes and party guidance. */
public interface VotingEventQueryPort {

    Page<VotingEventQueries.Listing> list(VotingEventQueries.Filter filter);

    /** @param id Chamber id, e.g. "2313792-92". */
    Optional<VotingEventQueries.Detail> detail(String id);
}
