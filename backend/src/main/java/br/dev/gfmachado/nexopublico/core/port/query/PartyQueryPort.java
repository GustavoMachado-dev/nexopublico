package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;

import java.util.List;
import java.util.Optional;

/** Read port of the parties: list with metrics and detail with members and migrations. */
public interface PartyQueryPort {

    /** Parties with deputies in the legislative term. */
    List<PartyQueries.Listing> list(int term);

    Optional<PartyQueries.Detail> detail(int id, int term);
}
