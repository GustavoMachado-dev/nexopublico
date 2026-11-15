package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.Visits;

/** Contagens de visitas por período, mais a origem das visitas e os acessos a arquivos dos últimos 30 dias. */
public record VisitsResultDTO(Visits contagens, OriginsAndAccesses origens) {}
