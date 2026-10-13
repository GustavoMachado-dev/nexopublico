package br.dev.gfmachado.nexopublico.core.rule;

/** Percentual com uma casa decimal; null quando não há base (denominador zero). */
public final class Percentual {

    private Percentual() {}

    public static Double de(long parte, long total) {
        if (total <= 0) return null;
        return Math.round(parte * 1000.0 / total) / 10.0;
    }
}
