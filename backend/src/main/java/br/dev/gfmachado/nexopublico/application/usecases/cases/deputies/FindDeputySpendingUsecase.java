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
 * Spending da cota de um deputado num ano (e mês): totais por categoria, lançamentos paginados com a
 * avaliação "acima do padrão" e a mediana anual da Câmara para comparação.
 */
@Component
public class FindDeputySpendingUsecase implements Usecase<DeputySpendingFilterDTO, DeputySpendingResultDTO> {

    private final DeputyPort deputies;
    private final ExpensePort expenses;
    private final SpendingSummaryPort summaries;

    public FindDeputySpendingUsecase(DeputyPort deputies, ExpensePort expenses, SpendingSummaryPort summaries) {
        this.deputies = deputies;
        this.expenses = expenses;
        this.summaries = summaries;
    }

    @Override
    public DeputySpendingResultDTO execute(DeputySpendingFilterDTO filter) {
        // 1. o deputado existe?
        DeputySummary deputy = deputies.findByChamberId(filter.chamberId())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", filter.chamberId()));

        // 2. totais por categoria (de leitura.gasto_mensal, já agregado)
        List<CategorySpending> byCategory = expenses.totalsByCategory(deputy.id(), filter.year(), filter.month());
        long total = byCategory.stream().mapToLong(CategorySpending::netTotal).sum();
        int entries = byCategory.stream().mapToInt(CategorySpending::entries).sum();

        // 3. lançamentos filtrados e paginados
        Page<Expense> page = expenses.list(filter.toCriterion(deputy.id()));

        // 4. avaliação de cada lançamento contra a estatística da sua categoria (regra pura do core)
        Map<Integer, CategoryStatistics> statistics = summaries.statistics(filter.year());
        List<AssessedExpense> evaluated = SpendingAssessment.evaluate(page.items(), statistics);

        // 5. mediana da Câmara, só comparável com o ano inteiro
        Long median = null;
        if (filter.month() == null) {
            OptionalLong m = summaries.annualSpendingMedian(filter.year());
            median = m.isPresent() ? m.getAsLong() : null;
        }

        return new DeputySpendingResultDTO(
                deputy, filter.year(), filter.month(), total, entries, median, byCategory,
                expenses.totalsByMonth(deputy.id(), filter.year()),
                new Page<>(evaluated, page.page(), page.size(), page.total()));
    }
}
