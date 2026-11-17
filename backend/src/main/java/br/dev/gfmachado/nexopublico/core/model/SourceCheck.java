package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonValue;

import java.time.OffsetDateTime;

/**
 * Result of a lightweight call to the Chamber.
 *
 * @param ok          Answered 200 in the expected format.
 * @param httpStatus  Response status, or null if there was no response (timeout, network).
 * @param publishedAt When the Chamber published the reference file (Last-Modified), only for {@code ARQUIVOS}.
 * @param detail     Reason for the failure, or null.
 */
public record SourceCheck(Target target, OffsetDateTime verifiedAt, boolean ok, Integer httpStatus,
                               Integer latencyMs, OffsetDateTime publishedAt, String detail) {

    public enum Target implements CodedEnum {
        /** Dados Abertos REST API (api/v2). */
        API("API"),
        /** Bulk files portal, the source of almost everything the site shows. */
        FILES("ARQUIVOS");

        private final String code;

        Target(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Target fromCode(String code) { return CodedEnum.fromCode(Target.class, code); }
    }
}
