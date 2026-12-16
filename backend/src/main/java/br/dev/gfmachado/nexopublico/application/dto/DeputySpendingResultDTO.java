package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.Page;

import java.util.List;

/**
 * Output of FindDeputySpendingUsecase. Amounts in cents.
 *
 * month is null when there is no month filter. netTotal is the total for the
 * period across all categories, even with a category filter.
 * annualChamberMedian is the deputies' median annual spending, or null when
 * there is a month filter (not comparable) or it has not yet been calculated.
 *
 * byMonth contains 12 spending values in month order, from January to December,
 * without the month filter: the chart shows the whole year and highlights the
 * chosen month.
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
    Page<AssessedExpense> entriesPage
) {}
