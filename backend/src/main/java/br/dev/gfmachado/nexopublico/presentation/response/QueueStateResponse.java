package br.dev.gfmachado.nexopublico.presentation.response;

import java.util.List;

/**
 * State da fila de cargas do painel: a tarefa em execução (ou null), as pendentes (na ordem) e as já terminadas
 * (mais recentes primeiro).
 */
public record QueueStateResponse(
        DataLoadTaskResponse executando,
        List<DataLoadTaskResponse> pendentes,
        List<DataLoadTaskResponse> concluidas
) {}
