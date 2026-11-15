package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;

import java.util.List;
import java.util.Optional;

public interface PartyQueryPort {

    /** Parties com deputados na legislatura. */
    List<PartyQueries.Listing> listar(int legislatura);

    Optional<PartyQueries.Detail> detalhe(int id, int legislatura);
}
