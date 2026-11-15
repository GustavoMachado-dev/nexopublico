package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Uma tarefa da fila de cargas do painel.
 *
 * @param situacao PENDENTE, EXECUTANDO, CONCLUIDA, FALHOU ou CANCELADA.
 * @param etapas   resultado por recurso (cada etapa da Câmara), preenchido ao vivo enquanto executa.
 */
public record DataLoadTaskResponse(
        long id,
        String tipo,
        int valor,
        boolean forcar,
        String descricao,
        String situacao,
        OffsetDateTime enfileiradaEm,
        OffsetDateTime iniciadaEm,
        OffsetDateTime concluidaEm,
        String erro,
        List<DataLoadResultResponse> etapas
) {}
