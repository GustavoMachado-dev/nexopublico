package br.dev.gfmachado.nexopublico.repository.mapping;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.repository.entity.DeputyEntity;

/** Conversion of the deputy JPA entity into the {@code core} read model. */
public final class DeputyEntityMapper {

    private DeputyEntityMapper() {}

    public static DeputySummary toSummary(DeputyEntity e) {
        return new DeputySummary(e.getId(), e.getChamberId(), e.getParliamentaryName());
    }
}
