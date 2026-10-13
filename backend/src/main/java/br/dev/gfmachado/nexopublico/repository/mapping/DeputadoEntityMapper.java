package br.dev.gfmachado.nexopublico.repository.mapping;

import br.dev.gfmachado.nexopublico.core.model.DeputadoResumo;
import br.dev.gfmachado.nexopublico.repository.entity.DeputadoEntity;

public final class DeputadoEntityMapper {

    private DeputadoEntityMapper() {}

    public static DeputadoResumo toResumo(DeputadoEntity e) {
        return new DeputadoResumo(e.getId(), e.getIdCamara(), e.getNomeParlamentar());
    }
}
