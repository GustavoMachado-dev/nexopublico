package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Result de uma chamada leve à Câmara.
 *
 * @param ok          Respondeu 200 no formato esperado.
 * @param httpStatus  Status da resposta, ou null se não houve resposta (tempo esgotado, rede).
 * @param publishedAt Quando a Câmara publicou o arquivo de referência (Last-Modified), só para ARQUIVOS.
 * @param detail     Reason da falha, ou null.
 */
public record SourceCheck(Target target, OffsetDateTime verifiedAt, boolean ok, Integer httpStatus,
                               Integer latencyMs, OffsetDateTime publishedAt, String detail) {

    public enum Target {
        /** API REST de Data Abertos (api/v2). */
        API,
        /** Portal dos arquivos em massa, de onde vem quase tudo o que o site mostra. */
        ARQUIVOS
    }
}
