package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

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
    private final SpendingSummaryPort resumos;

    public FindDeputySpendingUsecase(DeputyPort deputados, ExpensePort despesas, SpendingSummaryPort resumos) {
        this.deputados = deputados;
        this.despesas = despesas;
        this.resumos = resumos;
    }

    @Override
    public DeputySpendingResultDTO executar(DeputySpendingFilterDTO filtro) {
        // 1. o deputado existe?
        DeputySummary deputado = deputados.buscarPorIdCamara(filtro.idCamara())
                .orElseThrow(() -> new ResourceNotFoundException("deputado", filtro.idCamara()));

        // 2. totais por categoria (de leitura.gasto_mensal, já agregado)
        List<CategorySpending> porCategoria = despesas.totaisPorCategoria(deputado.id(), filtro.ano(), filtro.mes());
        long total = porCategoria.stream().mapToLong(CategorySpending::totalLiquido).sum();
        int lancamentos = porCategoria.stream().mapToInt(CategorySpending::lancamentos).sum();

        // 3. lançamentos filtrados e paginados
        Page<Expense> pagina = despesas.listar(filtro.toCriterio(deputado.id()));

        // 4. avaliação de cada lançamento contra a estatística da sua categoria (regra pura do core)
        Map<Integer, CategoryStatistics> estatisticas = resumos.estatisticas(filtro.ano());
        List<AssessedExpense> avaliadas = SpendingAssessment.avaliar(pagina.itens(), estatisticas);

        // 5. mediana da Câmara, só comparável com o ano inteiro
        Long mediana = null;
        if (filtro.mes() == null) {
            OptionalLong m = resumos.medianaGastoAnual(filtro.ano());
            mediana = m.isPresent() ? m.getAsLong() : null;
        }

        return new DeputySpendingResultDTO(
                deputado, filtro.ano(), filtro.mes(), total, lancamentos, mediana, porCategoria,
                despesas.totaisPorMes(deputado.id(), filtro.ano()),
                new Page<>(avaliadas, pagina.pagina(), pagina.tamanho(), pagina.total()));
    }
}
