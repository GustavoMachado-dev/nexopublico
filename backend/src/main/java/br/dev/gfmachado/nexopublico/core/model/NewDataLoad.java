package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Data de abertura de uma carga (linha de controle.carga).
 *
 * @param origin            URL do arquivo ou endpoint.
 * @param mappingVersion  Versão do conversor Raw → modelo usada.
 * @param contentHash      SHA-256 do arquivo; null para cargas pela API.
 * @param rawFile      Caminho do bruto guardado fora do banco; pode ser null.
 */
public record NewDataLoad(
        LoadSource source,
        String     resource,
        String     origin,
        int        mappingVersion,
        LocalDate  referenceStart,
        LocalDate  referenceEnd,
        byte[]     contentHash,
        String     rawFile
) {

    public enum LoadSource { ARQUIVO_ANUAL, API, SOB_DEMANDA }
}
