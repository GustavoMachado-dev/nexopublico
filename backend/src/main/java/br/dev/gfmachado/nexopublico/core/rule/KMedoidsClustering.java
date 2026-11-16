package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.IntStream;

/**
 * K-medoids clustering (PAM, Kaufman and Rousseeuw) over a distance matrix, plus the mean silhouette
 * to compare values of k.
 *
 *   1. BUILD: picks the medoids one by one, always the one that most reduces the sum of distances
 *   2. SWAP: swaps a medoid for a non-medoid while the swap reduces that sum
 *   3. each point goes to the group of its nearest medoid
 *
 * Uses the original distances, not projected coordinates: the clustering does not inherit the information loss
 * of the plane. Deterministic (ties broken by the lowest index). Groups are numbered from largest to smallest.
 */
public final class KMedoidsClustering {

    /** @param groups group of each point (0 = the largest); @param medoids index of each group's medoid. */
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

    /** Mean silhouette (−1 to 1): close to 1, well-separated groups; close to 0, overlapping groups. */
    public static double silhouette(double[][] d, int[] groups, int k) {
        int n = d.length;
        int[] size = new int[k];
        for (int g : groups) size[g]++;
        double sum = 0;
        for (int i = 0; i < n; i++) {
            double[] sumByGroup = new double[k];
            for (int j = 0; j < n; j++) if (j != i) sumByGroup[groups[j]] += d[i][j];
            int own = groups[i];
            if (size[own] <= 1) continue; // point alone in its group: silhouette 0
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
