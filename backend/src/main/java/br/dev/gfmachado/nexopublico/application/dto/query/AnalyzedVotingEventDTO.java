package br.dev.gfmachado.nexopublico.application.dto.query;

import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;

import java.util.List;
import java.util.Map;

/**
 * Voting event detail with what is calculated from it.
 *
 * @param cohesion   :: Rice index of each party (acronym → 0 to 1); only parties with {@code Sim} or {@code Não} votes.
 * @param dissenters :: Votes that differ from the {@code Sim}/{@code Não} guidance given to the deputy's own party.
 */
public record AnalyzedVotingEventDTO(VotingEventQueries.Detail detail, Map<String, Double> cohesion,
        List<VotingEventQueries.IndividualVote> dissenters) {
}
