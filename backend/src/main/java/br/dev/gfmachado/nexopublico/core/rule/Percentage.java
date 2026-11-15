package br.dev.gfmachado.nexopublico.core.rule;

/** Percentage com uma casa decimal; null quando não há base (denominador zero). */
public final class Percentage {

    private Percentage() {}

    public static Double from(long part, long total) {
        if (total <= 0) return null;
        return Math.round(part * 1000.0 / total) / 10.0;
    }
}
