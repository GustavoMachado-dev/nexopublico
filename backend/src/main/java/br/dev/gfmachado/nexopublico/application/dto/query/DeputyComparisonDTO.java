package br.dev.gfmachado.nexopublico.application.dto.query;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;

import java.util.List;

/**
 * @param pairs    :: Plenary vote agreement between each pair (null without voting events in common).
 * @param year     :: Year of the compared spending (null when not requested).
 * @param spending :: Totals per category of each deputy in the year, in the order of the requested ids.
 */
public record DeputyComparisonDTO(int term, List<DeputyQueries.ComparedProfile> profiles,
        List<Pair> pairs,
        Integer year, List<Spending> spending) {
    public record Pair(int deputyA, int deputyB, Double agreement, int votingEventsInCommon) {
    }
    public record Spending(int chamberId, List<CategorySpending> byCategory) {
    }
}
