package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta.VotoBinario;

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
public final class MatrizConcordancia {

    private final int[] deputados;              // índice → id do deputado
    private final Map<Integer, Integer> indice; // id → índice
    private final long[][] sim;
    private final long[][] nao;
    private final int votacoes;

    private MatrizConcordancia(int[] deputados, long[][] sim, long[][] nao, int votacoes) {
        this.deputados = deputados;
        this.sim = sim;
        this.nao = nao;
        this.votacoes = votacoes;
        this.indice = new HashMap<>();
        for (int i = 0; i < deputados.length; i++) indice.put(deputados[i], i);
    }

    public static MatrizConcordancia de(List<VotoBinario> votos) {
        int[] deps = votos.stream().mapToInt(VotoBinario::deputadoId).distinct().sorted().toArray();
        int[] vots = new TreeSet<>(votos.stream().map(VotoBinario::votacaoId).toList()).stream()
                .mapToInt(Integer::intValue).toArray();
        Map<Integer, Integer> iDep = new HashMap<>();
        for (int i = 0; i < deps.length; i++) iDep.put(deps[i], i);
        Map<Integer, Integer> iVot = new HashMap<>();
        for (int i = 0; i < vots.length; i++) iVot.put(vots[i], i);

        int palavras = (vots.length + 63) / 64;
        long[][] sim = new long[deps.length][palavras];
        long[][] nao = new long[deps.length][palavras];
        for (VotoBinario v : votos) {
            int d = iDep.get(v.deputadoId());
            int b = iVot.get(v.votacaoId());
            long[][] alvo = v.sim() ? sim : nao;
            alvo[d][b >>> 6] |= 1L << (b & 63);
        }
        return new MatrizConcordancia(deps, sim, nao, vots.length);
    }

    public int deputados() { return deputados.length; }
    public int votacoes()  { return votacoes; }
    public int deputadoNoIndice(int i) { return deputados[i]; }
    public Integer indiceDe(int deputadoId) { return indice.get(deputadoId); }

    /** Votações (Sim ou Não) do deputado no índice. */
    public int votos(int i) {
        int n = 0;
        for (int w = 0; w < sim[i].length; w++) n += Long.bitCount(sim[i][w] | nao[i][w]);
        return n;
    }

    public int emComum(int a, int b) {
        int n = 0;
        for (int w = 0; w < sim[a].length; w++) {
            n += Long.bitCount((sim[a][w] | nao[a][w]) & (sim[b][w] | nao[b][w]));
        }
        return n;
    }

    public int concordaram(int a, int b) {
        int n = 0;
        for (int w = 0; w < sim[a].length; w++) {
            n += Long.bitCount(sim[a][w] & sim[b][w]) + Long.bitCount(nao[a][w] & nao[b][w]);
        }
        return n;
    }

    /** Concordância de 0 a 1, ou NaN com menos de {@code minimoEmComum} votações em comum. */
    public double concordancia(int a, int b, int minimoEmComum) {
        int comum = emComum(a, b);
        return comum < minimoEmComum ? Double.NaN : (double) concordaram(a, b) / comum;
    }

    /**
     * Matriz de distâncias (1 − concordância) entre os índices informados. Pares sem votações suficientes
     * em comum recebem a distância média dos demais pares.
     */
    public double[][] distancias(int[] indices, int minimoEmComum) {
        int n = indices.length;
        double[][] d = new double[n][n];
        double soma = 0;
        int conhecidos = 0;
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                double c = concordancia(indices[i], indices[j], minimoEmComum);
                d[i][j] = d[j][i] = Double.isNaN(c) ? Double.NaN : 1 - c;
                if (!Double.isNaN(c)) {
                    soma += 1 - c;
                    conhecidos++;
                }
            }
        }
        double media = conhecidos == 0 ? 0.5 : soma / conhecidos;
        for (double[] linha : d) {
            for (int j = 0; j < n; j++) if (Double.isNaN(linha[j])) linha[j] = media;
        }
        return d;
    }

    @Override
    public String toString() {
        return "MatrizConcordancia[" + deputados.length + " deputados × " + votacoes + " votações, "
                + Arrays.stream(sim).mapToInt(l -> l.length).sum() * 16 + " bytes]";
    }
}
