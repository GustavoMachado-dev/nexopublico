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
        return new DataLoadResultResponse(r.loadId(), r.resource(), r.reference(), r.situation().code(),
                r.rowsRead(), r.rowsWritten(), r.rowsIgnored(), r.duration().toMillis(), r.error());
    }

    public static QueueStateResponse toResponse(DataLoadQueue.State e) {
        return new QueueStateResponse(
                e.running() == null ? null : toResponse(e.running()),
                e.pendingCount().stream().map(DataLoadResultMapper::toResponse).toList(),
                e.completedCount().stream().map(DataLoadResultMapper::toResponse).toList());
    }

    public static DataLoadTaskResponse toResponse(DataLoadQueue.Task t) {
        return new DataLoadTaskResponse(
                t.id(), t.kind().code().toLowerCase(), t.value(), t.force(), t.description(), t.situation().code(),
                toDateTime(t.queuedAt()), toDateTime(t.startedAt()), toDateTime(t.completedAt()), t.error(),
                t.steps().stream().map(DataLoadResultMapper::toResponse).toList());
    }

    private static OffsetDateTime toDateTime(Instant i) {
        return i == null ? null : i.atOffset(ZoneOffset.UTC);
    }
}
