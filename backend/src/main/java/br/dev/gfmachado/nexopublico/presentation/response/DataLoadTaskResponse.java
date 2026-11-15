package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Uma tarefa da fila de cargas do painel.
 *
 * @param situation PENDENTE, EXECUTANDO, CONCLUIDA, FALHOU ou CANCELADA.
 * @param steps   resultado por recurso (cada etapa da Câmara), preenchido ao vivo enquanto executa.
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
