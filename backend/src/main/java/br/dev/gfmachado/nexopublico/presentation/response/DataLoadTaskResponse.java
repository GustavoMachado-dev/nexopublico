package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * A task in the admin panel's data load queue.
 *
 * @param situation PENDENTE, EXECUTANDO, CONCLUIDA, FALHOU or CANCELADA.
 * @param steps     result per resource (each Chamber step), filled in live while it runs.
 */
public record DataLoadTaskResponse(
        long id,
        @JsonProperty("tipo") String kind,
        @JsonProperty("valor") int value,
        @JsonProperty("forcar") boolean force,
        @JsonProperty("descricao") String description,
        @JsonProperty("situacao") String situation,
        @JsonProperty("enfileiradaEm") OffsetDateTime queuedAt,
        @JsonProperty("iniciadaEm") OffsetDateTime startedAt,
        @JsonProperty("concluidaEm") OffsetDateTime completedAt,
        @JsonProperty("erro") String error,
        @JsonProperty("etapas") List<DataLoadResultResponse> steps
) {}
