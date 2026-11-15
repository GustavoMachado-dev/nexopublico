package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeProposalQueries;

import java.util.Optional;

public interface LegislativeProposalQueryPort {

    Page<LegislativeProposalQueries.Listing> listar(LegislativeProposalQueries.Filter filtro);

    Optional<LegislativeProposalQueries.Detail> detalhe(int id);
}
