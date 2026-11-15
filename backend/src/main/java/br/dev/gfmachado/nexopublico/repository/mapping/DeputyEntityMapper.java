package br.dev.gfmachado.nexopublico.repository.mapping;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.repository.entity.DeputyEntity;

public final class DeputyEntityMapper {

    private DeputyEntityMapper() {}

    public static DeputySummary toResumo(DeputyEntity e) {
        return new DeputySummary(e.getId(), e.getIdCamara(), e.getNomeParlamentar());
    }
}
