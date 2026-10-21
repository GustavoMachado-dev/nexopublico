package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.OrigensEAcessos;
import br.dev.gfmachado.nexopublico.core.model.Visitas;

/** Contagens de visitas por período, mais a origem das visitas e os acessos a arquivos dos últimos 30 dias. */
public record VisitasResultadoDTO(Visitas contagens, OrigensEAcessos origens) {}
