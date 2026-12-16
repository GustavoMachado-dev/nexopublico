package br.dev.gfmachado.nexopublico.application.dto.query;

import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;

import java.util.List;
import java.util.Map;

/**
 * Voting event detail with what is calculated from it.
 *
 * cohesion maps each party acronym to its Rice index, from 0 to 1; only parties
 * with Sim or Não votes are included. dissenters contains votes that differ
 * from the Sim/Não guidance given to the deputy's own party.
 */
public record AnalyzedVotingEventDTO(
    VotingEventQueries.Detail detail,
    Map<String, Double> cohesion,
    List<VotingEventQueries.IndividualVote> dissenters
) {}
