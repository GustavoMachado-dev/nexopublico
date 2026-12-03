package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * "Above the category baseline" rule ("acima do padrão da categoria"; robust z-score, Iglewicz and Hoaglin):
 *
 *   z = 0.6745 × (amount − median) ÷ MAD      above the baseline when z > 3.5
 *
 * When the MAD is zero (more than half of the expense entries have the same amount), z does not exist; in that
 * case the entry is above the baseline if it exceeds both the 90th percentile and the median.
 * Only positive entries are assessed: negative ones are reversals.
 */
public final class SpendingAssessment {

    static final double NORMAL_CONSTANT = 0.6745;
    static final double Z_LIMIT = 3.5;

    private SpendingAssessment() {}

    /** Calculates a category's statistics from the year's amounts. Ignores non-positive amounts. */
    public static CategoryStatistics calculate(int expenseKindId, long[] values) {
        /** Positive amounts only, sorted. */
        long[] positives = Arrays.stream(values)
            .filter(v -> v > 0)
            .sorted()
        .toArray();

        if (positives.length == 0) return new CategoryStatistics(expenseKindId, 0, 0, 0, 0);

        long median = Statistics.median(positives);

        return new CategoryStatistics(
            expenseKindId,
            positives.length,
            median,
            Statistics.mad(positives, median),
            Statistics.percentile(positives, 90)
        );
    }

    /** Whether the amount is above its category's baseline; never for non-positive amounts or empty statistics. */
    public static boolean aboveNormal(long value, CategoryStatistics statistic) {
        if (statistic == null || statistic.entries() == 0 || value <= 0) return false;

        /** Zero MAD: z does not exist; above both the 90th percentile and the median. */
        if (statistic.mad() == 0) {
            return value > statistic.p90() && value > statistic.median();
        }

        /** Robust z above the limit. */
        double z = NORMAL_CONSTANT * (value - statistic.median()) / statistic.mad();
        return z > Z_LIMIT;
    }

    /** Assesses each expense entry against its category's statistics. */
    public static List<AssessedExpense> evaluate(List<Expense> expenses, Map<Integer, CategoryStatistics> byCategory) {
        return expenses.stream()
            .map(d -> new AssessedExpense(d, aboveNormal(d.netAmount(), byCategory.get(d.expenseKindId()))))
        .toList();
    }
}
