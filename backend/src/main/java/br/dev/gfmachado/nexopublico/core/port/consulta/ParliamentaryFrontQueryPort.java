package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.ParliamentaryFrontQueries;

import java.util.Optional;

public interface ParliamentaryFrontQueryPort {

    Page<ParliamentaryFrontQueries.Listing> listar(ParliamentaryFrontQueries.Filter filtro);

    Optional<ParliamentaryFrontQueries.Detail> detalhe(int id);
}
