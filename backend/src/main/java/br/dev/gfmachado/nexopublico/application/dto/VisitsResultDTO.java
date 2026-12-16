package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.Visits;

/** Visit counts per period, plus the origin of the visits and the file accesses of the last 30 days. */
public record VisitsResultDTO(
    Visits counts,
    OriginsAndAccesses origins
) {}
