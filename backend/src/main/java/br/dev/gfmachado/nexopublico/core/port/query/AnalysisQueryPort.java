package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;

import java.util.List;

/** Raw data for the numerical analyses computed in memory in the core. */
public interface AnalysisQueryPort {

    /** {@code Sim}/{@code Não} votes in the Plenary roll-call voting events of the legislative term. */
    List<AnalysisQueries.BinaryVote> plenaryVotes(int term);

    /** Most recent party and state of each deputy in the legislative term (Chamber id). */
    List<AnalysisQueries.DeputyRef> deputies(int term);

    /** Members (deputy ids) of each parliamentary front in the legislative term. */
    List<AnalysisQueries.FrontMembers> frontMembers(int term);

    /** Time spent per legislative body in the year's processing steps; kinds = acronyms (e.g. PL) or empty for all. */
    List<AnalysisQueries.Bottleneck> bottlenecks(int year, List<String> kinds, int minPassages);
}
