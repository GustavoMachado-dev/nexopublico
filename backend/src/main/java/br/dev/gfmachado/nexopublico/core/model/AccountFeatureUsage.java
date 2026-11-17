package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Usage of account features, for the aggregate public statistics (usage metrics): accounts that, at query time,
 * receive alerts, have saved AI reports or have an active API key.
 */
public enum AccountFeatureUsage implements CodedEnum {
    /** Follows at least one item and receives the e-mails (frequency other than {@code NONE}). */
    ALERTS("ALERTAS"),
    /** Has at least one saved AI report. */
    REPORTS("RELATORIOS"),
    /** Has at least one active API key. */
    API_KEYS("CHAVES");

    private final String code;

    AccountFeatureUsage(String code) { this.code = code; }

    /** Stored or published code: part of the contract, independent of the constant's name. */
    @JsonValue @Override public String code() { return code; }
    @Override public String toString() { return code; }
    public static AccountFeatureUsage fromCode(String code) { return CodedEnum.fromCode(AccountFeatureUsage.class, code); }
}
