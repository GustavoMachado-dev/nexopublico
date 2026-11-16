package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * State of the admin panel's data load queue: the running task (or null), the pending ones (in order) and the
 * finished ones (most recent first).
 */
public record QueueStateResponse(
        @JsonProperty("executando") DataLoadTaskResponse running,
        @JsonProperty("pendentes") List<DataLoadTaskResponse> pendingCount,
        @JsonProperty("concluidas") List<DataLoadTaskResponse> completedCount
) {}
