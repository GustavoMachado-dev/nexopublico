package br.dev.gfmachado.nexopublico.presentation.response;

/**
 * @param situacao CONCLUIDA, SEM_MUDANCAS, INDISPONIVEL, FALHOU ou RECUSADA (o arquivo não passou na validação de
 *                 formato ou de sanidade; o banco continua com a carga anterior).
 */
public record ResultadoCargaResponse(
        Integer cargaId,
        String  recurso,
        Integer referencia,
        String  situacao,
        int     linhasLidas,
        int     linhasGravadas,
        int     linhasIgnoradas,
        long    duracaoMs,
        String  erro
) {}
