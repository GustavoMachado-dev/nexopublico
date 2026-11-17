package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonValue;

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

    public enum LoadSource implements CodedEnum {
        ANNUAL_FILE("ARQUIVO_ANUAL"), API("API"), ON_DEMAND("SOB_DEMANDA");

        private final String code;

        LoadSource(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static LoadSource fromCode(String code) { return CodedEnum.fromCode(LoadSource.class, code); }
    }
}
