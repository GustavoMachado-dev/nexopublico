package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.Page;

import java.util.List;

/**
 * Output of FindDeputySpendingUsecase. Amounts in cents.
 *
 * @param netTotal            Total for the period (all categories), even with a category filter.
 * 
 * @param annualChamberMedian Median annual spending of the deputies; null when
 *                            there is a month filter
 *                            (not comparable) or not yet calculated.
 *
 * @param byMonth             Spending for each month of the year (12 values), without
 *                            the month filter: the chart shows the whole
 *                            year and highlights the chosen month.
 */
public record DeputySpendingResultDTO(
                DeputySummary deputy,
                int year,
                Integer month,
                long netTotal,
                int entries,
                Long annualChamberMedian,
                List<CategorySpending> byCategory,
                List<Long> byMonth,
                Page<AssessedExpense> entriesPage) {
}
