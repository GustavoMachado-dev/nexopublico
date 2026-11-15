package br.dev.gfmachado.nexopublico.application.dto;

import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.Page;

import java.util.List;

/**
 * Saída de FindDeputySpendingUsecase. Valores em centavos.
 *
 * @param totalLiquido       Total no período (todas as categorias), mesmo com
 *                           filtro de categoria.
 * @param medianaCamaraAnual Mediana do gasto anual dos deputados; null quando
 *                           há filtro de mês
 *                           (não é comparável) ou ainda não calculada.
 *
 * @param porMes             Gasto de cada mês do ano (12 valores), sem o filtro
 *                           de mês: o gráfico mostra o ano
 *                           inteiro e destaca o mês escolhido.
 */
public record DeputySpendingResultDTO(
                DeputySummary deputado,
                int ano,
                Integer mes,
                long totalLiquido,
                int lancamentos,
                Long medianaCamaraAnual,
                List<CategorySpending> porCategoria,
                List<Long> porMes,
                Page<AssessedExpense> lancamentosPagina) {
}
