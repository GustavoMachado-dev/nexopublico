package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;
import br.dev.gfmachado.nexopublico.presentation.response.QueueStateResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DataLoadResultResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DataLoadTaskResponse;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

public final class DataLoadResultMapper {

    private DataLoadResultMapper() {}

    public static DataLoadResultResponse toResponse(DataLoadResultDTO r) {
        return new DataLoadResultResponse(r.cargaId(), r.recurso(), r.referencia(), r.situacao().name(),
                r.linhasLidas(), r.linhasGravadas(), r.linhasIgnoradas(), r.duration().toMillis(), r.erro());
    }

    public static QueueStateResponse toResponse(DataLoadQueue.State e) {
        return new QueueStateResponse(
                e.executando() == null ? null : toResponse(e.executando()),
                e.pendentes().stream().map(DataLoadResultMapper::toResponse).toList(),
                e.concluidas().stream().map(DataLoadResultMapper::toResponse).toList());
    }

    public static DataLoadTaskResponse toResponse(DataLoadQueue.Task t) {
        return new DataLoadTaskResponse(
                t.id(), t.tipo().name().toLowerCase(), t.valor(), t.forcar(), t.descricao(), t.situacao().name(),
                toDateTime(t.enfileiradaEm()), toDateTime(t.iniciadaEm()), toDateTime(t.concluidaEm()), t.erro(),
                t.etapas().stream().map(DataLoadResultMapper::toResponse).toList());
    }

    private static OffsetDateTime toDateTime(Instant i) {
        return i == null ? null : i.atOffset(ZoneOffset.UTC);
    }
}
