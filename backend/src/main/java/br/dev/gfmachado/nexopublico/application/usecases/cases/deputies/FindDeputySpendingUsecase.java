package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingFilterDTO;
import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.port.DeputyPort;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import br.dev.gfmachado.nexopublico.core.port.SpendingSummaryPort;
import br.dev.gfmachado.nexopublico.core.rule.SpendingAssessment;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/**
 * A deputy's allowance (CEAP) spending in a year (and month): totals per category, paginated
 * entries with the "above the baseline" assessment and the Chamber's annual median for
 * comparison.
 */
@Component
public class FindDeputySpendingUsecase implements Usecase<DeputySpendingFilterDTO, DeputySpendingResultDTO> {

    private final DeputyPort deputies;
    private final ExpensePort expenses;
    private final SpendingSummaryPort summaries;

    /** Receives the deputy and expense stores and the yearly spending summaries. */
    public FindDeputySpendingUsecase(
        DeputyPort deputies,
        ExpensePort expenses,
        SpendingSummaryPort summaries
    ) {
        this.deputies = deputies;
        this.expenses = expenses;
        this.summaries = summaries;
    }

    /**
     * Checks the deputy before reading the totals, the page of entries and their assessment.
     * Amounts are in cents.
     *
     * @throws ResourceNotFoundException (404) when the deputy does not exist
     */
    @Override
    public DeputySpendingResultDTO execute(DeputySpendingFilterDTO filter) {
        // 1. does the deputy exist?
        DeputySummary deputy = (deputies.findByChamberId(filter.chamberId())
            .orElseThrow(() -> new ResourceNotFoundException("deputado", filter.chamberId()))
        );

        // 2. totals per category (from leitura.gasto_mensal, already aggregated)
        List<CategorySpending> byCategory = expenses.totalsByCategory(
            deputy.id(),
            filter.year(),
            filter.month()
        );

        long total = (byCategory
            .stream()
            .mapToLong(CategorySpending::netTotal)
            .sum()
        );

        int entries = (byCategory
            .stream()
            .mapToInt(CategorySpending::entries)
            .sum()
        );

        // 3. filtered and paginated entries
        Page<Expense> page = expenses.list(filter.toCriterion(deputy.id()));

        // 4. assessment of each entry against its category's statistics (pure core rule)
        Map<Integer, CategoryStatistics> statistics = summaries.statistics(filter.year());
        List<AssessedExpense> evaluated = SpendingAssessment.evaluate(page.items(), statistics);

        // 5. Chamber median, only comparable with the whole year
        Long median = annualMedian(filter);

        return new DeputySpendingResultDTO(
            deputy,
            filter.year(),
            filter.month(),
            total,
            entries,
            median,
            byCategory,
            expenses.totalsByMonth(deputy.id(), filter.year()),
            new Page<>(
                evaluated,
                page.page(),
                page.size(),
                page.total()
            )
        );
    }

    /**
     * Chamber's annual median spending, in cents; null with a month filter or before the year's
     * median is calculated.
     */
    private Long annualMedian(DeputySpendingFilterDTO filter) {
        if (filter.month() != null) {
            return null;
        }

        OptionalLong m = summaries.annualSpendingMedian(filter.year());
        return m.isPresent() ? m.getAsLong() : null;
    }
}
