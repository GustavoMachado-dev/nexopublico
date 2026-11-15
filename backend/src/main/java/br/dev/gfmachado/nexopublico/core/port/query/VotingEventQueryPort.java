package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;

import java.util.Optional;

public interface VotingEventQueryPort {

    Page<VotingEventQueries.Listing> listar(VotingEventQueries.Filter filtro);

    /** @param id Id da Câmara, ex.: "2313792-92". */
    Optional<VotingEventQueries.Detail> detalhe(String id);
}
