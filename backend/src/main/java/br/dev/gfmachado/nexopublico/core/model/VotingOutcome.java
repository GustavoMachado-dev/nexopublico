package br.dev.gfmachado.nexopublico.core.model;

import java.util.Locale;

/**
 * Outcome of a voting event. The Chamber reports approved/rejected for most voting events; for separate-vote
 * requests (destaques) and some text votes, the field comes empty and the outcome appears only in the description
 * ("Mantido o texto", "Suprimido o texto", "Aprovado o requerimento"). Without either, the outcome is unknown
 * (null).
 *
 * <p>The same rule exists in SQL, for filtering: {@code VotingEventQueryAdapter.RESULT}.
 */
public enum VotingOutcome {
    APROVADA, REJEITADA, TEXTO_MANTIDO, TEXTO_SUPRIMIDO;

    public static VotingOutcome from(Boolean approved, String description) {
        if (approved != null) return approved ? APROVADA : REJEITADA;
        if (description == null) return null;
        String d = description.strip().toLowerCase(Locale.ROOT);
        if (d.startsWith("aprovad")) return APROVADA;
        if (d.startsWith("rejeitad")) return REJEITADA;
        if (d.startsWith("mantid")) return TEXTO_MANTIDO;
        if (d.startsWith("suprimid")) return TEXTO_SUPRIMIDO;
        return null;
    }

    /** Value of the filter parameter ("aprovada", "texto-mantido"...), or null. */
    public static VotingOutcome fromParameter(String value) {
        return value == null ? null : valueOf(value.toUpperCase(Locale.ROOT).replace('-', '_'));
    }
}
