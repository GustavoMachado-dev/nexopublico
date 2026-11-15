package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Arrays;

/**
 * Estatísticas robustas sobre valores inteiros (centavos).
 * Mediana e MAD não são distorcidos pelos próprios extremos, ao contrário de média e desvio padrão.
 */
public final class Statistics {

    private Statistics() {}

    /** Mediana de valores já ordenados. Com quantidade par, média dos dois centrais (arredondada para baixo). */
    public static long mediana(long[] sorted) {
        requireNonEmpty(sorted);
        int n = sorted.length;
        return n % 2 == 1
                ? sorted[n / 2]
                : Math.floorDiv(sorted[n / 2 - 1] + sorted[n / 2], 2);
    }

    /** Desvio absoluto mediano: mediana de |x - mediana|. */
    public static long mad(long[] sorted, long mediana) {
        requireNonEmpty(sorted);
        long[] deviations = new long[sorted.length];
        for (int i = 0; i < sorted.length; i++) deviations[i] = Math.abs(sorted[i] - mediana);
        Arrays.sort(deviations);
        return mediana(deviations);
    }

    /** Percentil pelo método do posto mais próximo (sempre um valor observado). */
    public static long percentile(long[] sorted, int p) {
        requireNonEmpty(sorted);
        if (p < 0 || p > 100) throw new IllegalArgumentException("Percentil fora de 0..100: " + p);
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.max(rank, 1) - 1];
    }

    private static void requireNonEmpty(long[] valores) {
        if (valores.length == 0) throw new IllegalArgumentException("Sem valores");
    }
}
