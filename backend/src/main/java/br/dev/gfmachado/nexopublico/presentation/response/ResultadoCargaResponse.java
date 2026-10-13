package br.dev.gfmachado.nexopublico.presentation.response;

/** @param situacao CONCLUIDA, SEM_MUDANCAS, INDISPONIVEL ou FALHOU. */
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
