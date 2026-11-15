package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * Clustering por k-medoides (PAM, Kaufman e Rousseeuw) sobre uma matriz de distâncias, e a silhueta
 * média para comparar valores de k.
 *
 *   1. BUILD: escolhe os medoides um a um, sempre o que mais reduz a soma das distâncias
 *   2. SWAP: troca um medoide por um não medoide enquanto a troca reduzir essa soma
 *   3. cada ponto fica no grupo do medoide mais próximo
 *
 * Usa as distâncias originais, não coordenadas projetadas: o agrupamento não herda a perda de informação
 * do plano. Determinístico (empates pelo menor índice). Os grupos saem numerados do maior para o menor.
 */
public final class KMedoidsClustering {

    /** @param groups grupo de cada ponto (0 = o maior); @param medoids índice do medoide de cada grupo. */
    public record Result(int[] groups, int[] medoids) {}

    private static final int MAX_SWAPS = 200;

    private KMedoidsClustering() {}

    public static Result group(double[][] d, int k) {
        int n = d.length;
        if (k < 1 || k > n) throw new IllegalArgumentException("k fora de 1.." + n + ": " + k);
        int[] medoids = build(d, k);
        double cost = cost(d, medoids);
        for (int t = 0; t < MAX_SWAPS; t++) {
            int bestPosition = -1, melhorPonto = -1;
            double bestCost = cost;
            for (int pos = 0; pos < k; pos++) {
                int original = medoids[pos];
                for (int p = 0; p < n; p++) {
                    if (contains(medoids, p)) continue;
                    medoids[pos] = p;
                    double c = cost(d, medoids);
                    if (c < bestCost - 1e-12) {
                        bestCost = c;
                        bestPosition = pos;
                        melhorPonto = p;
                    }
                }
                medoids[pos] = original;
            }
            if (bestPosition < 0) break;
            medoids[bestPosition] = melhorPonto;
            cost = bestCost;
        }
        return sortBySize(d, medoids);
    }

    /** Silhouette média (−1 a 1): perto de 1, grupos bem separados; perto de 0, grupos que se misturam. */
    public static double silhouette(double[][] d, int[] groups, int k) {
        int n = d.length;
        int[] size = new int[k];
        for (int g : groups) size[g]++;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double[] sumByGroup = new double[k];
            for (int j = 0; j < n; j++) if (j != i) sumByGroup[groups[j]] += d[i][j];
            int own = groups[i];
            if (size[own] <= 1) continue; // ponto sozinho no grupo: silhueta 0
            double a = sumByGroup[own] / (size[own] - 1);
            double b = Double.POSITIVE_INFINITY;
            for (int g = 0; g < k; g++) {
                if (g != own && size[g] > 0) b = Math.min(b, sumByGroup[g] / size[g]);
            }
            double largest = Math.max(a, b);
            if (largest > 0 && Double.isFinite(b)) sum += (b - a) / largest;
        }
        return sum / n;
    }

    private static int[] build(double[][] d, int k) {
        int n = d.length;
        int[] medoids = new int[k];
        double[] nearest = new double[n];
        Arrays.fill(nearest, Double.POSITIVE_INFINITY);
        for (int m = 0; m < k; m++) {
            int chosen = -1;
            double best = Double.POSITIVE_INFINITY;
            for (int c = 0; c < n; c++) {
                if (contains(medoids, m, c)) continue;
                double total = 0;
                for (int i = 0; i < n; i++) total += Math.min(nearest[i], d[i][c]);
                if (total < best) {
                    best = total;
                    chosen = c;
                }
            }
            medoids[m] = chosen;
            for (int i = 0; i < n; i++) nearest[i] = Math.min(nearest[i], d[i][chosen]);
        }
        return medoids;
    }

    private static double cost(double[][] d, int[] medoids) {
        double total = 0;
        for (double[] line : d) {
            double smallest = Double.POSITIVE_INFINITY;
            for (int m : medoids) smallest = Math.min(smallest, line[m]);
            total += smallest;
        }
        return total;
    }

    private static Result sortBySize(double[][] d, int[] medoids) {
        int n = d.length, k = medoids.length;
        int[] groups = new int[n];
        int[] size = new int[k];
        for (int i = 0; i < n; i++) {
            int best = 0;
            for (int g = 1; g < k; g++) if (d[i][medoids[g]] < d[i][medoids[best]]) best = g;
            groups[i] = best;
            size[best]++;
        }
        Integer[] order = IntStream.range(0, k).boxed()
                .sorted(Comparator.<Integer>comparingInt(g -> -size[g]).thenComparingInt(g -> medoids[g]))
                .toArray(Integer[]::new);
        int[] newIndex = new int[k];
        int[] newMedoids = new int[k];
        for (int pos = 0; pos < k; pos++) {
            newIndex[order[pos]] = pos;
            newMedoids[pos] = medoids[order[pos]];
        }
        for (int i = 0; i < n; i++) groups[i] = newIndex[groups[i]];
        return new Result(groups, newMedoids);
    }

    private static boolean contains(int[] v, int x) {
        return contains(v, v.length, x);
    }

    private static boolean contains(int[] v, int until, int x) {
        for (int i = 0; i < until; i++) if (v[i] == x) return true;
        return false;
    }
}
