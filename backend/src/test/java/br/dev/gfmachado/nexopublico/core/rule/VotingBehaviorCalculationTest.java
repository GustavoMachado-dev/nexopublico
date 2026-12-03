package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VotingBehaviorCalculationTest {

    @Test
    void loyaltyAlignmentAndScore() {
        List<CaucusVotingGuidance> guidances = List.of(
                new CaucusVotingGuidance(1, "Fdr PT-PCdoB-PV", "Sim"),
                new CaucusVotingGuidance(1, "Governo", "Sim"),
                new CaucusVotingGuidance(2, "Fdr PT-PCdoB-PV", "Liberado"),
                new CaucusVotingGuidance(2, "Governo", "Não"));
        List<RollCallVote> votes = List.of(
                new RollCallVote(1, 10, 7, "PT", "Sim", true),
                new RollCallVote(1, 11, 7, "PT", "Não", true),
                // caucus not identified
                new RollCallVote(1, 12, 8, "PDT", "Sim", true),
                // ignored
                new RollCallVote(1, 13, 9, "PL", "Artigo 17", true),
                // Liberado: does not count toward loyalty
                new RollCallVote(2, 10, 7, "PT", "Sim", true),
                // committee: tally only
                new RollCallVote(3, 10, 7, "PT", "Sim", false));

        VotingBehavior r = VotingBehaviorCalculation.calculate(votes, guidances);

        assertThat(r.plenaryVotes()).isEqualTo(4);
        assertThat(r.votesWithCaucus()).isEqualTo(3);
        assertThat(r.deputies()).contains(
                new VotingBehavior.Deputy(10, 1, 1, 2, 1),
                new VotingBehavior.Deputy(11, 1, 0, 1, 0),
                new VotingBehavior.Deputy(12, 0, 0, 1, 1));
        assertThat(r.scores()).contains(
                new VotingBehavior.PartyVoteTally(1, 7, 1, 1, 0, 0, "Sim"),
                new VotingBehavior.PartyVoteTally(2, 7, 1, 0, 0, 0, "Liberado"),
                new VotingBehavior.PartyVoteTally(3, 7, 1, 0, 0, 0, null));
    }
}
