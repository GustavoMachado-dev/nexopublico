package br.dev.gfmachado.nexopublico.core.exception;

import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * The Chamber file failed validation and the data load was undone: the database keeps the last good load.
 * Thrown inside the data load transaction, so the rollback happens before any write takes effect.
 */
public class DataLoadRejectedException extends RuntimeException {

    public enum Reason implements CodedEnum {
        /** Columns used by the load scripts are missing: the Chamber changed the file format. */
        FORMAT("FORMATO"),
        /** The file came empty, shrank too much or had too many rows discarded during conversion. */
        SANITY("SANIDADE");

        private final String code;

        Reason(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Reason fromCode(String code) { return CodedEnum.fromCode(Reason.class, code); }
    }

    private final Reason reason;

    public DataLoadRejectedException(Reason reason, String message) {
        super(message);
        this.reason = reason;
    }

    public Reason reason() { return reason; }
}
