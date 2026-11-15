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

    private final DeputyPort deputados;
    private final ExpensePort despesas;
    private final SpendingSummaryPort summaries;

    public FindDeputySpendingUsecase(DeputyPort deputados, ExpensePort despesas, SpendingSummaryPort summaries) {
        this.deputados = deputados;
        this.despesas = despesas;
        this.summaries = summaries;
    }

    @Override
    public DeputySpendingResultDTO execute(DeputySpendingFilterDTO filter) {
        // 1. o deputado existe?
        DeputySummary deputado = deputados.findByChamberId(filter.idCamara())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", filter.idCamara()));

        // 2. totais por categoria (de leitura.gasto_mensal, já agregado)
        List<CategorySpending> porCategoria = despesas.totalsByCategory(deputado.id(), filter.ano(), filter.mes());
        long total = porCategoria.stream().mapToLong(CategorySpending::totalLiquido).sum();
        int lancamentos = porCategoria.stream().mapToInt(CategorySpending::lancamentos).sum();

        // 3. lançamentos filtrados e paginados
        Page<Expense> pagina = despesas.list(filter.toCriterion(deputado.id()));

        // 4. avaliação de cada lançamento contra a estatística da sua categoria (regra pura do core)
        Map<Integer, CategoryStatistics> statistics = summaries.statistics(filter.ano());
        List<AssessedExpense> evaluated = SpendingAssessment.evaluate(pagina.itens(), statistics);

        // 5. mediana da Câmara, só comparável com o ano inteiro
        Long mediana = null;
        if (filter.mes() == null) {
            OptionalLong m = summaries.annualSpendingMedian(filter.ano());
            mediana = m.isPresent() ? m.getAsLong() : null;
        }

        return new DeputySpendingResultDTO(
                deputado, filter.ano(), filter.mes(), total, lancamentos, mediana, porCategoria,
                despesas.totalsByMonth(deputado.id(), filter.ano()),
                new Page<>(evaluated, pagina.pagina(), pagina.size(), pagina.total()));
    }
}
