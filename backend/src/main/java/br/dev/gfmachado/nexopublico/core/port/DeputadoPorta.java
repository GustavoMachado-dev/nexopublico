package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.DeputadoResumo;

import java.util.Optional;

public interface DeputadoPorta {

    Optional<DeputadoResumo> buscarPorIdCamara(int idCamara);
}
