package br.dev.gfmachado.nexopublico.application.dto.query;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;

import java.util.List;

/**
 * Holds deputy profiles, pairwise plenary vote agreement and spending totals
 * for a legislative term. The year is null when the request omits spending.
 * Spending entries contain category totals for that year and follow the order
 * of the requested deputy IDs.
 */
public record DeputyComparisonDTO(
    int term,
    List<DeputyQueries.ComparedProfile> profiles,
    List<Pair> pairs,
    Integer year,
    List<Spending> spending
) {

    /**
     * Holds the plenary vote agreement and the number of shared voting events
     * for two deputies. Agreement is null when they share no voting events.
     */
    public record Pair(
        int deputyA,
        int deputyB,
        Double agreement,
        int votingEventsInCommon
    ) {}

    /** Holds a deputy's spending totals by category for the comparison year. */
    public record Spending(
        int chamberId,
        List<CategorySpending> byCategory
    ) {}
}
