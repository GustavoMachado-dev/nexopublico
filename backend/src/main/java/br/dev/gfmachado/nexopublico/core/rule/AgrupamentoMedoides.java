package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Agrupamento por k-medoides (PAM, Kaufman e Rousseeuw) sobre uma matriz de distâncias, e a silhueta
 * média para comparar valores de k.
 *
 *   1. BUILD: escolhe os medoides um a um, sempre o que mais reduz a soma das distâncias
 *   2. SWAP: troca um medoide por um não medoide enquanto a troca reduzir essa soma
 *   3. cada ponto fica no grupo do medoide mais próximo
 *
 * Usa as distâncias originais, não coordenadas projetadas: o agrupamento não herda a perda de informação
 * do plano. Determinístico (empates pelo menor índice). Os grupos saem numerados do maior para o menor.
 */
public final class AgrupamentoMedoides {

    /** @param grupos grupo de cada ponto (0 = o maior); @param medoides índice do medoide de cada grupo. */
    public record Resultado(int[] grupos, int[] medoides) {}

    private static final int MAXIMO_TROCAS = 200;

    private AgrupamentoMedoides() {}

    public static Resultado agrupar(double[][] d, int k) {
        int n = d.length;
        if (k < 1 || k > n) throw new IllegalArgumentException("k fora de 1.." + n + ": " + k);
        int[] medoides = construir(d, k);
        double custo = custo(d, medoides);
        for (int t = 0; t < MAXIMO_TROCAS; t++) {
            int melhorPosicao = -1, melhorPonto = -1;
            double melhorCusto = custo;
            for (int pos = 0; pos < k; pos++) {
                int original = medoides[pos];
                for (int p = 0; p < n; p++) {
                    if (contem(medoides, p)) continue;
                    medoides[pos] = p;
                    double c = custo(d, medoides);
                    if (c < melhorCusto - 1e-12) {
                        melhorCusto = c;
                        melhorPosicao = pos;
                        melhorPonto = p;
                    }
                }
                medoides[pos] = original;
            }
            if (melhorPosicao < 0) break;
            medoides[melhorPosicao] = melhorPonto;
            custo = melhorCusto;
        }
        return ordenarPorTamanho(d, medoides);
    }

    /** Silhueta média (−1 a 1): perto de 1, grupos bem separados; perto de 0, grupos que se misturam. */
    public static double silhueta(double[][] d, int[] grupos, int k) {
        int n = d.length;
        int[] tamanho = new int[k];
        for (int g : grupos) tamanho[g]++;
        double soma = 0;
        for (int i = 0; i < n; i++) {
            double[] somaPorGrupo = new double[k];
            for (int j = 0; j < n; j++) if (j != i) somaPorGrupo[grupos[j]] += d[i][j];
            int proprio = grupos[i];
            if (tamanho[proprio] <= 1) continue; // ponto sozinho no grupo: silhueta 0
            double a = somaPorGrupo[proprio] / (tamanho[proprio] - 1);
            double b = Double.POSITIVE_INFINITY;
            for (int g = 0; g < k; g++) {
                if (g != proprio && tamanho[g] > 0) b = Math.min(b, somaPorGrupo[g] / tamanho[g]);
            }
            double maior = Math.max(a, b);
            if (maior > 0 && Double.isFinite(b)) soma += (b - a) / maior;
        }
        return soma / n;
    }

    private static int[] construir(double[][] d, int k) {
        int n = d.length;
        int[] medoides = new int[k];
        double[] maisProximo = new double[n];
        Arrays.fill(maisProximo, Double.POSITIVE_INFINITY);
        for (int m = 0; m < k; m++) {
            int escolhido = -1;
            double melhor = Double.POSITIVE_INFINITY;
            for (int c = 0; c < n; c++) {
                if (contem(medoides, m, c)) continue;
                double total = 0;
                for (int i = 0; i < n; i++) total += Math.min(maisProximo[i], d[i][c]);
                if (total < melhor) {
                    melhor = total;
                    escolhido = c;
                }
            }
            medoides[m] = escolhido;
            for (int i = 0; i < n; i++) maisProximo[i] = Math.min(maisProximo[i], d[i][escolhido]);
        }
        return medoides;
    }

    private static double custo(double[][] d, int[] medoides) {
        double total = 0;
        for (double[] linha : d) {
            double menor = Double.POSITIVE_INFINITY;
            for (int m : medoides) menor = Math.min(menor, linha[m]);
            total += menor;
        }
        return total;
    }

    private static Resultado ordenarPorTamanho(double[][] d, int[] medoides) {
        int n = d.length, k = medoides.length;
        int[] grupos = new int[n];
        int[] tamanho = new int[k];
        for (int i = 0; i < n; i++) {
            int melhor = 0;
            for (int g = 1; g < k; g++) if (d[i][medoides[g]] < d[i][medoides[melhor]]) melhor = g;
            grupos[i] = melhor;
            tamanho[melhor]++;
        }
        Integer[] ordem = IntStream.range(0, k).boxed()
                .sorted(Comparator.<Integer>comparingInt(g -> -tamanho[g]).thenComparingInt(g -> medoides[g]))
                .toArray(Integer[]::new);
        int[] novoIndice = new int[k];
        int[] novosMedoides = new int[k];
        for (int pos = 0; pos < k; pos++) {
            novoIndice[ordem[pos]] = pos;
            novosMedoides[pos] = medoides[ordem[pos]];
        }
        for (int i = 0; i < n; i++) grupos[i] = novoIndice[grupos[i]];
        return new Resultado(grupos, novosMedoides);
    }

    private static boolean contem(int[] v, int x) {
        return contem(v, v.length, x);
    }

    private static boolean contem(int[] v, int ate, int x) {
        for (int i = 0; i < ate; i++) if (v[i] == x) return true;
        return false;
    }
}
