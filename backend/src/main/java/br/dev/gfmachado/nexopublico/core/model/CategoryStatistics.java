package br.dev.gfmachado.nexopublico.core.model;

/**
 * Distribution of the amounts of an expense category in a year, positive entries only.
 * Amounts in cents.
 *
 * @param mad Median absolute deviation: median of |amount - median|.
 * @param p90 90th percentile.
 */
public record CategoryStatistics(int expenseKindId, int entries, long median, long mad, long p90) {}
