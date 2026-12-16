package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;
import br.dev.gfmachado.nexopublico.presentation.response.QueueStateResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DataLoadResultResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DataLoadTaskResponse;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** HTTP conversions of data load results to the admin responses. */
public final class DataLoadResultMapper {

    /** Static helpers only; the class is not instantiated. */
    private DataLoadResultMapper() {}

    /** Maps a data load result; the situation is sent as its code and the duration in milliseconds. */
    public static DataLoadResultResponse toResponse(DataLoadResultDTO r) {
        return new DataLoadResultResponse(
            r.loadId(),
            r.resource(),
            r.reference(),
            r.situation().code(),
            r.rowsRead(),
            r.rowsWritten(),
            r.rowsIgnored(),
            r.duration().toMillis(),
            r.error()
        );
    }

    /** Maps the queue state: the running task, the pending tasks and the completed tasks. */
    public static QueueStateResponse toResponse(DataLoadQueue.State e) {
        /** With no task running, the running task is sent as null. */
        return new QueueStateResponse(
            e.running() == null
                ? null
                : toResponse(e.running()),
            e.pendingCount()
                .stream()
                .map(DataLoadResultMapper::toResponse)
                .toList(),
            e.completedCount()
                .stream()
                .map(DataLoadResultMapper::toResponse)
                .toList()
        );
    }

    /** Maps a queue task with its steps; the kind code is sent in lowercase and the instants as UTC date-times. */
    public static DataLoadTaskResponse toResponse(DataLoadQueue.Task t) {
        return new DataLoadTaskResponse(
            t.id(),
            t.kind().code().toLowerCase(),
            t.value(),
            t.force(),
            t.description(),
            t.situation().code(),
            toDateTime(t.queuedAt()),
            toDateTime(t.startedAt()),
            toDateTime(t.completedAt()),
            t.error(),
            t.steps()
                .stream()
                .map(DataLoadResultMapper::toResponse)
                .toList()
        );
    }

    /** Instant as a UTC date-time; a missing instant stays null. */
    private static OffsetDateTime toDateTime(Instant i) {
        return i == null
            ? null
            : i.atOffset(ZoneOffset.UTC);
    }
}
