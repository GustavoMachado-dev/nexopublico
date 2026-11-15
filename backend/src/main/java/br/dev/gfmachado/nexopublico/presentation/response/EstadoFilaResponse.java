package br.dev.gfmachado.nexopublico.presentation.response;

import java.util.List;

/**
 * Estado da fila de cargas do painel: a tarefa em execução (ou null), as pendentes (na ordem) e as já terminadas
 * (mais recentes primeiro).
 */
public record EstadoFilaResponse(
        TarefaCargaResponse executando,
        List<TarefaCargaResponse> pendentes,
        List<TarefaCargaResponse> concluidas
) {}
