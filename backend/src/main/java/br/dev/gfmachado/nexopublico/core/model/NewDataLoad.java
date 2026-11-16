package br.dev.gfmachado.nexopublico.core.model;

import java.time.LocalDate;

/**
 * Data used to open a data load (a row of {@code controle.carga}).
 *
 * @param origin            URL of the file or endpoint.
 * @param mappingVersion  Version of the Raw → model converter used.
 * @param contentHash      SHA-256 of the file; null for loads through the API.
 * @param rawFile      Path of the raw file stored outside the database; may be null.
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
