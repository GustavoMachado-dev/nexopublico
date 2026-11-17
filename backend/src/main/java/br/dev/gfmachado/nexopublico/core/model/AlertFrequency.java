package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonValue;

/** How often the account receives alerts: one e-mail per day, one per week (Monday) or none. */
public enum AlertFrequency implements CodedEnum {
    DAILY("DIARIA"), WEEKLY("SEMANAL"), NONE("NENHUMA");

    private final String code;

    AlertFrequency(String code) { this.code = code; }

    /** Stored or published code: part of the contract, independent of the constant's name. */
    @JsonValue @Override public String code() { return code; }
    @Override public String toString() { return code; }
    public static AlertFrequency fromCode(String code) { return CodedEnum.fromCode(AlertFrequency.class, code); }
}
