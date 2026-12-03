package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;

import java.util.Optional;

/** Read port of the parliamentary fronts: list and detail with members. */
public interface ParliamentaryFrontQueryPort {

    Page<ParliamentaryFrontQueries.Listing> list(ParliamentaryFrontQueries.Filter filter);

    Optional<ParliamentaryFrontQueries.Detail> detail(int id);
}
