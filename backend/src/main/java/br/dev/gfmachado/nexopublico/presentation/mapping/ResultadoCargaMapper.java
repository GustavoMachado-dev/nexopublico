package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.service.FilaDeCargas;
import br.dev.gfmachado.nexopublico.presentation.response.EstadoFilaResponse;
import br.dev.gfmachado.nexopublico.presentation.response.ResultadoCargaResponse;
import br.dev.gfmachado.nexopublico.presentation.response.TarefaCargaResponse;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public final class ResultadoCargaMapper {

    private ResultadoCargaMapper() {}

    public static ResultadoCargaResponse toResponse(ResultadoCargaDTO r) {
        return new ResultadoCargaResponse(r.cargaId(), r.recurso(), r.referencia(), r.situacao().name(),
                r.linhasLidas(), r.linhasGravadas(), r.linhasIgnoradas(), r.duracao().toMillis(), r.erro());
    }

    public static EstadoFilaResponse toResponse(FilaDeCargas.Estado e) {
        return new EstadoFilaResponse(
                e.executando() == null ? null : toResponse(e.executando()),
                e.pendentes().stream().map(ResultadoCargaMapper::toResponse).toList(),
                e.concluidas().stream().map(ResultadoCargaMapper::toResponse).toList());
    }

    public static TarefaCargaResponse toResponse(FilaDeCargas.Tarefa t) {
        return new TarefaCargaResponse(
                t.id(), t.tipo().name().toLowerCase(), t.valor(), t.forcar(), t.descricao(), t.situacao().name(),
                aData(t.enfileiradaEm()), aData(t.iniciadaEm()), aData(t.concluidaEm()), t.erro(),
                t.etapas().stream().map(ResultadoCargaMapper::toResponse).toList());
    }

    private static OffsetDateTime aData(Instant i) {
        return i == null ? null : i.atOffset(ZoneOffset.UTC);
    }
}
