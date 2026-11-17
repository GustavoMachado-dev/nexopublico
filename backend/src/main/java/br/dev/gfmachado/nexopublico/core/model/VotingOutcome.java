package br.dev.gfmachado.nexopublico.core.model;

import com.fasterxml.jackson.annotation.JsonValue;

import java.util.Locale;

/**
 * Outcome of a voting event. The Chamber reports approved/rejected for most voting events; for separate-vote
 * requests (destaques) and some text votes, the field comes empty and the outcome appears only in the description
 * ("Mantido o texto", "Suprimido o texto", "Aprovado o requerimento"). Without either, the outcome is unknown
 * (null).
 *
 * <p>The same rule exists in SQL, for filtering: {@code VotingEventQueryAdapter.RESULT}.
 */
public enum VotingOutcome implements CodedEnum {
    APPROVED("APROVADA"), REJECTED("REJEITADA"), TEXT_KEPT("TEXTO_MANTIDO"), TEXT_REMOVED("TEXTO_SUPRIMIDO");

    private final String code;

    VotingOutcome(String code) { this.code = code; }

    /** Stored or published code: part of the contract, independent of the constant's name. */
    @JsonValue @Override public String code() { return code; }
    @Override public String toString() { return code; }
    public static VotingOutcome fromCode(String code) { return CodedEnum.fromCode(VotingOutcome.class, code); }

    public static VotingOutcome from(Boolean approved, String description) {
        if (approved != null) return approved ? APPROVED : REJECTED;
        if (description == null) return null;
        String d = description.strip().toLowerCase(Locale.ROOT);
        if (d.startsWith("aprovad")) return APPROVED;
        if (d.startsWith("rejeitad")) return REJECTED;
        if (d.startsWith("mantid")) return TEXT_KEPT;
        if (d.startsWith("suprimid")) return TEXT_REMOVED;
        return null;
    }

    /** Value of the filter parameter ("aprovada", "texto-mantido"...), or null. */
    public static VotingOutcome fromParameter(String value) {
        return value == null ? null : fromCode(value.toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
