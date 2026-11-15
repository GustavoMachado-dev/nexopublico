package br.dev.gfmachado.nexopublico.core.rule;

/**
 * Índice de Rice: quanto uma bancada votou unida.
 *
 *   Rice = |Sim − Não| ÷ (Sim + Não)
 *
 * 1 = todos votaram igual; 0 = dividida ao meio. Abstenções e obstruções não entram.
 */
public final class VotingCohesion {

    private VotingCohesion() {}

    /** Null quando ninguém votou Sim ou Não. */
    public static Double rice(int sim, int nao) {
        int total = sim + nao;
        if (total == 0) return null;
        return Math.round(Math.abs(sim - nao) * 1000.0 / total) / 1000.0;
    }
}
