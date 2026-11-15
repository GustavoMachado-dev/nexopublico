package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries.BinaryVote;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Concordância de voto entre todos os pares de deputados, com bitsets.
 *
 * Cada deputado vira dois vetores de bits sobre as votações: "votou Sim" e "votou Não". Para um par:
 *   em comum    = popcount((simA | naoA) & (simB | naoB))
 *   concordaram = popcount(simA & simB) + popcount(naoA & naoB)
 * Uma legislatura (~600 deputados × ~1.800 votações) cabe em menos de 300 KB, e os ~180 mil pares
 * são comparados em milissegundos, sem consultar o banco.
 */
public final class AgreementMatrix {

    private final int[] deputados;              // índice → id do deputado
    private final Map<Integer, Integer> indice; // id → índice
    private final long[][] sim;
    private final long[][] nao;
    private final int votacoes;

    private AgreementMatrix(int[] deputados, long[][] sim, long[][] nao, int votacoes) {
        this.deputados = deputados;
        this.sim = sim;
        this.nao = nao;
        this.votacoes = votacoes;
        this.indice = new HashMap<>();
        for (int i = 0; i < deputados.length; i++) indice.put(deputados[i], i);
    }

    public static AgreementMatrix from(List<BinaryVote> votos) {
        int[] deps = votos.stream().mapToInt(BinaryVote::deputadoId).distinct().sorted().toArray();
        int[] votes = new TreeSet<>(votos.stream().map(BinaryVote::votacaoId).toList()).stream()
                .mapToInt(Integer::intValue).toArray();
        Map<Integer, Integer> iDep = new HashMap<>();
        for (int i = 0; i < deps.length; i++) iDep.put(deps[i], i);
        Map<Integer, Integer> iVote = new HashMap<>();
        for (int i = 0; i < votes.length; i++) iVote.put(votes[i], i);

        int words = (votes.length + 63) / 64;
        long[][] sim = new long[deps.length][words];
        long[][] nao = new long[deps.length][words];
        for (BinaryVote v : votos) {
            int d = iDep.get(v.deputadoId());
            int b = iVote.get(v.votacaoId());
            long[][] alvo = v.sim() ? sim : nao;
            alvo[d][b >>> 6] |= 1L << (b & 63);
        }
        return new AgreementMatrix(deps, sim, nao, votes.length);
    }

    public int deputados() { return deputados.length; }
    public int votacoes()  { return votacoes; }
    public int deputyInIndex(int i) { return deputados[i]; }
    public Integer indexOf(int deputadoId) { return indice.get(deputadoId); }

    /** Votações (Sim ou Não) do deputado no índice. */
    public int votos(int i) {
        int n = 0;
        for (int w = 0; w < sim[i].length; w++) n += Long.bitCount(sim[i][w] | nao[i][w]);
        return n;
    }

    public int inCommon(int a, int b) {
        int n = 0;
        for (int w = 0; w < sim[a].length; w++) {
            n += Long.bitCount((sim[a][w] | nao[a][w]) & (sim[b][w] | nao[b][w]));
        }
        return n;
    }

    public int agreed(int a, int b) {
        int n = 0;
        for (int w = 0; w < sim[a].length; w++) {
            n += Long.bitCount(sim[a][w] & sim[b][w]) + Long.bitCount(nao[a][w] & nao[b][w]);
        }
        return n;
    }

    /** Concordância de 0 a 1, ou NaN com menos de {@code minInCommon} votações em comum. */
    public double concordancia(int a, int b, int minInCommon) {
        int common = inCommon(a, b);
        return common < minInCommon ? Double.NaN : (double) agreed(a, b) / common;
    }

    /**
     * Matriz de distâncias (1 − concordância) entre os índices informados. Pares sem votações suficientes
     * em comum recebem a distância média dos demais pares.
     */
    public double[][] distances(int[] indexes, int minInCommon) {
        int n = indexes.length;
        double[][] d = new double[n][n];
        double sum = 0;
        int knownCount = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double c = concordancia(indexes[i], indexes[j], minInCommon);
                d[i][j] = d[j][i] = Double.isNaN(c) ? Double.NaN : 1 - c;
                if (!Double.isNaN(c)) {
                    sum += 1 - c;
                    knownCount++;
                }
            }
        }
        double mean = knownCount == 0 ? 0.5 : sum / knownCount;
        for (double[] line : d) {
            for (int j = 0; j < n; j++) if (Double.isNaN(line[j])) line[j] = mean;
        }
        return d;
    }

    @Override
    public String toString() {
        return "MatrizConcordancia[" + deputados.length + " deputados × " + votacoes + " votações, "
                + Arrays.stream(sim).mapToInt(l -> l.length).sum() * 16 + " bytes]";
    }
}
