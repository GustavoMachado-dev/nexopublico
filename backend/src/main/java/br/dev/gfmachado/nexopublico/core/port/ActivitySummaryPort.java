package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.VotingBehavior;
import br.dev.gfmachado.nexopublico.core.model.CaucusVotingGuidance;
import br.dev.gfmachado.nexopublico.core.model.RollCallVote;

import java.util.List;

/** Parliamentary activity summaries ({@code leitura} schema), beyond spending. */
public interface ActivitySummaryPort {

    /** Votes from every roll-call voting event of the year, flagging the Plenary ones. */
    List<RollCallVote> rollCallVotes(int year);

    /** Caucus voting guidance for the Plenary roll-call voting events of the year. */
    List<CaucusVotingGuidance> plenaryGuidances(int year);

    /**
     * Persists, in one transaction: party loyalty and government alignment in {@code resumo_deputado} and the
     * per-party tally in {@code votacao_partido}, for the voting events of the year.
     */
    void persistBehavior(int year, VotingBehavior behavior);

    /**
     * Recalculates in {@code resumo_deputado}, in one transaction: attendance at Plenary roll-call voting events
     * (only while the deputy was in office), attendance at meetings of the legislative bodies the deputy was a
     * member of, and legislative output.
     */
    void recalculateAttendanceAndOutput(int year);
}
