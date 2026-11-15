package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;

import java.util.Optional;

public interface DeputyPort {

    Optional<DeputySummary> buscarPorIdCamara(int idCamara);
}
