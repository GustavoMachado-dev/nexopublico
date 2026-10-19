package br.dev.gfmachado.nexopublico.core.model;

import java.time.OffsetDateTime;

/**
 * Resultado de uma chamada leve à Câmara.
 *
 * @param ok          Respondeu 200 no formato esperado.
 * @param statusHttp  Status da resposta, ou null se não houve resposta (tempo esgotado, rede).
 * @param publicadoEm Quando a Câmara publicou o arquivo de referência (Last-Modified), só para ARQUIVOS.
 * @param detalhe     Motivo da falha, ou null.
 */
public record VerificacaoFonte(Alvo alvo, OffsetDateTime verificadaEm, boolean ok, Integer statusHttp,
                               Integer latenciaMs, OffsetDateTime publicadoEm, String detalhe) {

    public enum Alvo {
        /** API REST de Dados Abertos (api/v2). */
        API,
        /** Portal dos arquivos em massa, de onde vem quase tudo o que o site mostra. */
        ARQUIVOS
    }
}
