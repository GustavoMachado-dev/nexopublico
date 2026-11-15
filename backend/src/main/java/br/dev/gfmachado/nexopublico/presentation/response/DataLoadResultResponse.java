package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * @param situation CONCLUIDA, SEM_MUDANCAS, INDISPONIVEL, FALHOU ou RECUSADA (o arquivo não passou na validação de
 *                 formato ou de sanidade; o banco continua com a carga anterior).
 */
public record DataLoadResultResponse(
        @JsonProperty("cargaId") Integer loadId,
        @JsonProperty("recurso") String  resource,
        @JsonProperty("referencia") Integer reference,
        @JsonProperty("situacao") String  situation,
        @JsonProperty("linhasLidas") int     rowsRead,
        @JsonProperty("linhasGravadas") int     rowsWritten,
        @JsonProperty("linhasIgnoradas") int     rowsIgnored,
        @JsonProperty("duracaoMs") long    durationMs,
        @JsonProperty("erro") String  error
) {}
