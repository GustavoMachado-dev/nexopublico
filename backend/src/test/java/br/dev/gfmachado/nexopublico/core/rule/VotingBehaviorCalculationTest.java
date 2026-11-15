package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class VotingBehaviorCalculationTest {

    @Test
    void fidelidadeAlinhamentoEPlacar() {
        List<CaucusVotingGuidance> orientacoes = List.of(
                new CaucusVotingGuidance(1, "Fdr PT-PCdoB-PV", "Sim"),
                new CaucusVotingGuidance(1, "Governo", "Sim"),
                new CaucusVotingGuidance(2, "Fdr PT-PCdoB-PV", "Liberado"),
                new CaucusVotingGuidance(2, "Governo", "Não"));
        List<RollCallVote> votos = List.of(
                new RollCallVote(1, 10, 7, "PT", "Sim", true),
                new RollCallVote(1, 11, 7, "PT", "Não", true),
                new RollCallVote(1, 12, 8, "PDT", "Sim", true),        // bancada não identificada
                new RollCallVote(1, 13, 9, "PL", "Artigo 17", true),   // ignorado
                new RollCallVote(2, 10, 7, "PT", "Sim", true),         // Liberado: não conta na fidelidade
                new RollCallVote(3, 10, 7, "PT", "Sim", false));       // comissão: só placar

        VotingBehavior r = VotingBehaviorCalculation.calcular(votos, orientacoes);

        assertThat(r.votosPlenario()).isEqualTo(4);
        assertThat(r.votosComBancada()).isEqualTo(3);
        assertThat(r.deputados()).contains(
                new VotingBehavior.Deputy(10, 1, 1, 2, 1),
                new VotingBehavior.Deputy(11, 1, 0, 1, 0),
                new VotingBehavior.Deputy(12, 0, 0, 1, 1));
        assertThat(r.placares()).contains(
                new VotingBehavior.PartyVoteTally(1, 7, 1, 1, 0, 0, "Sim"),
                new VotingBehavior.PartyVoteTally(2, 7, 1, 0, 0, 0, "Liberado"),
                new VotingBehavior.PartyVoteTally(3, 7, 1, 0, 0, 0, null));
    }
}
