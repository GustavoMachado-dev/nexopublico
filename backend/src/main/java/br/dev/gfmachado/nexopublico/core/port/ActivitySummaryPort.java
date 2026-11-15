package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;

import java.util.List;

/** Resumos de atividade parlamentar (esquema leitura), além dos gastos. */
public interface ActivitySummaryPort {

    /** Votos de todas as votações nominais do ano, marcando as do Plenário. */
    List<RollCallVote> votosNominais(int ano);

    /** Orientações das votações nominais do Plenário no ano. */
    List<CaucusVotingGuidance> orientacoesPlenario(int ano);

    /**
     * Grava, numa transação: fidelidade e alinhamento em resumo_deputado e o placar por partido em
     * votacao_partido, para as votações do ano.
     */
    void gravarComportamento(int ano, VotingBehavior comportamento);

    /**
     * Recalcula em resumo_deputado, numa transação: presença em votações nominais do Plenário (só quando o
     * deputado estava em exercício), presença em reuniões dos órgãos de que era membro e produção legislativa.
     */
    void recalcularPresencaEProducao(int ano);
}
