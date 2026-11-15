package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;

import java.util.Optional;

public interface LegislativeProposalQueryPort {

    Page<LegislativeProposalQueries.Listing> listar(LegislativeProposalQueries.Filter filtro);

    Optional<LegislativeProposalQueries.Detail> detalhe(int id);
}
