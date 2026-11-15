package br.dev.gfmachado.nexopublico.application.dto.query;

import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;

import java.util.List;
import java.util.Map;

/**
 * Detail da votação com o que é calculado sobre ela.
 *
 * @param cohesion      :: Índice de Rice de cada partido (sigla → 0 a 1); só
 *                    partidos com votos Sim ou Não.
 * @param dissenters :: Votos diferentes da orientação Sim/Não recebida pelo
 *                    próprio partido.
 */
public record AnalyzedVotingEventDTO(VotingEventQueries.Detail detail, Map<String, Double> cohesion,
        List<VotingEventQueries.IndividualVote> dissenters) {
}
