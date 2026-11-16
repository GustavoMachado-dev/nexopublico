package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Rice index: how united a caucus voted.
 *
 *   Rice = |Sim − Não| ÷ (Sim + Não)
 *
 * 1 = everyone voted the same; 0 = split down the middle. Abstentions and obstructions are excluded.
 */
public final class VotingCohesion {

    private VotingCohesion() {}

    /** Null when nobody voted Sim or Não. */
    public static Double rice(int yes, int no) {
        int total = yes + no;
        if (total == 0) return null;
        return Math.round(Math.abs(yes - no) * 1000.0 / total) / 1000.0;
    }
}
