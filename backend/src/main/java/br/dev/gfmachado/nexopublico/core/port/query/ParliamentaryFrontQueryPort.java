package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;

import java.util.Optional;

public interface ParliamentaryFrontQueryPort {

    Page<ParliamentaryFrontQueries.Listing> list(ParliamentaryFrontQueries.Filter filter);

    Optional<ParliamentaryFrontQueries.Detail> detalhe(int id);
}
