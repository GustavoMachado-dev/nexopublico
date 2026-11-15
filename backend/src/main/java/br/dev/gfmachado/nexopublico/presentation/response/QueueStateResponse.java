package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * State da fila de cargas do painel: a tarefa em execução (ou null), as pendentes (na ordem) e as já terminadas
 * (mais recentes primeiro).
 */
public record QueueStateResponse(
        @JsonProperty("executando") DataLoadTaskResponse running,
        @JsonProperty("pendentes") List<DataLoadTaskResponse> pendingCount,
        @JsonProperty("concluidas") List<DataLoadTaskResponse> completedCount
) {}
