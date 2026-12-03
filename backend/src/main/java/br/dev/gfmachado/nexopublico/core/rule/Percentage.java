package br.dev.gfmachado.nexopublico.core.rule;

/** Percentage with one decimal place; null when there is no base (zero denominator). */
public final class Percentage {

    private Percentage() {}

    /** {@code part} as a percentage of {@code total}, rounded to one decimal place; null when total ≤ 0. */
    public static Double from(long part, long total) {
        if (total <= 0) return null;
        return Math.round(part * 1000.0 / total) / 10.0;
    }
}
