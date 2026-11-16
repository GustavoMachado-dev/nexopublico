package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;

import java.util.Collection;
import java.util.Map;
import java.util.OptionalLong;

/** Spending-related tables of the {@code leitura} schema. */
public interface SpendingSummaryPort {

    /** Statistics for each category in the year (category id → statistics). */
    Map<Integer, CategoryStatistics> statistics(int year);

    /** Median annual spending of the deputies who had expense entries in the year, in cents. */
    OptionalLong annualSpendingMedian(int year);

    /**
     * Recalculates, in one transaction, the spending summaries of the year: per-category statistics (the given
     * ones), monthly spending and the spending columns of {@code resumo_deputado}.
     */
    void recalculateYear(int year, Collection<CategoryStatistics> statistics);
}
