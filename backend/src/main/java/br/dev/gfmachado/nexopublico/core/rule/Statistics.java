package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Arrays;

/**
 * Robust statistics over integer values (cents).
 * Median and MAD are not distorted by the extremes themselves, unlike mean and standard deviation.
 */
public final class Statistics {

    private Statistics() {}

    /** Median of already sorted values. With an even count, the mean of the two middle ones (rounded down). */
    public static long median(long[] sorted) {
        requireNonEmpty(sorted);
        int n = sorted.length;
        return n % 2 == 1
                ? sorted[n / 2]
                : Math.floorDiv(sorted[n / 2 - 1] + sorted[n / 2], 2);
    }

    /** Median absolute deviation: median of |x - median|. */
    public static long mad(long[] sorted, long median) {
        requireNonEmpty(sorted);
        long[] deviations = new long[sorted.length];
        for (int i = 0; i < sorted.length; i++) deviations[i] = Math.abs(sorted[i] - median);
        Arrays.sort(deviations);
        return median(deviations);
    }

    /** Percentile by the nearest-rank method (always an observed value). */
    public static long percentile(long[] sorted, int p) {
        requireNonEmpty(sorted);
        if (p < 0 || p > 100) throw new IllegalArgumentException("Percentil fora de 0..100: " + p);
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.max(rank, 1) - 1];
    }

    /** Rejects an empty array: there is no median or percentile of nothing. */
    private static void requireNonEmpty(long[] values) {
        if (values.length == 0) throw new IllegalArgumentException("Sem valores");
    }
}
