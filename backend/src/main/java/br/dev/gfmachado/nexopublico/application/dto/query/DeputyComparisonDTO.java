package br.dev.gfmachado.nexopublico.application.dto.query;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;

import java.util.List;

/**
 * @param pairs  :: Concordância de voto no Plenário entre cada par (null semvotações em comum).
 * @param year    :: Ano dos gastos comparados (null quando não pedido).
 * @param spending :: Totals por categoria de cada deputado no ano, na ordem dos ids pedidos.
 */
public record DeputyComparisonDTO(int term, List<DeputyQueries.ComparedProfile> profiles,
        List<Pair> pairs,
        Integer year, List<Spending> spending) {
    public record Pair(int deputyA, int deputyB, Double agreement, int votingEventsInCommon) {
    }
    public record Spending(int chamberId, List<CategorySpending> byCategory) {
    }
}
