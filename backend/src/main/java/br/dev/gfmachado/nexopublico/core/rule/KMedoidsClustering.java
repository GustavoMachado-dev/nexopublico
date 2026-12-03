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

    /** Groups the points around k medoids; the groups are numbered from the largest (0) to the smallest. */
    public static Result group(double[][] d, int k) {
        int n = d.length;
        if (k < 1 || k > n) throw new IllegalArgumentException("k fora de 1.." + n + ": " + k);

        /** BUILD: initial medoids, chosen one by one. */
        int[] medoids = build(d, k);
        double cost = cost(d, medoids);

        /**
         * SWAP: each round tries every non-medoid in every medoid position and applies the swap that most reduces
         * the cost; stops when no swap reduces it.
         */
        for (int t = 0; t < MAX_SWAPS; t++) {
            int bestPosition = -1, bestPoint = -1;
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
                        bestPoint = p;
                    }
                }
                medoids[pos] = original;
            }
            if (bestPosition < 0) break;
            medoids[bestPosition] = bestPoint;
            cost = bestCost;
        }

        /** Each point goes to the group of its nearest medoid. */
        return sortBySize(d, medoids);
    }

    /** Mean silhouette (−1 to 1): close to 1, well-separated groups; close to 0, overlapping groups. */
    public static double silhouette(double[][] d, int[] groups, int k) {
        int n = d.length;

        /** Size of each group. */
        int[] size = new int[k];
        for (int g : groups) size[g]++;

        double sum = 0;
        for (int i = 0; i < n; i++) {
            /** Sum of the distances from i to the points of each group. */
            double[] sumByGroup = new double[k];
            for (int j = 0; j < n; j++) if (j != i) sumByGroup[groups[j]] += d[i][j];
            int own = groups[i];

            /** Point alone in its group: silhouette 0. */
            if (size[own] <= 1) continue;

            /** a: mean distance to its own group; b: mean distance to the nearest other group. */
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

    /** BUILD: each new medoid is the candidate that most reduces the sum of distances to the nearest medoid. */
    private static int[] build(double[][] d, int k) {
        int n = d.length;
        int[] medoids = new int[k];

        /** Distance from each point to its nearest medoid so far. */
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

    /** Sum of the distances from each point to its nearest medoid. */
    private static double cost(double[][] d, int[] medoids) {
        double total = 0;
        for (double[] line : d) {
            double smallest = Double.POSITIVE_INFINITY;
            for (int m : medoids) smallest = Math.min(smallest, line[m]);
            total += smallest;
        }
        return total;
    }

    /** Assigns each point to its nearest medoid and renumbers the groups by size (ties: the lowest medoid first). */
    private static Result sortBySize(double[][] d, int[] medoids) {
        int n = d.length, k = medoids.length;

        /** Nearest medoid of each point, and the size of each group. */
        int[] groups = new int[n];
        int[] size = new int[k];
        for (int i = 0; i < n; i++) {
            int best = 0;
            for (int g = 1; g < k; g++) if (d[i][medoids[g]] < d[i][medoids[best]]) best = g;
            groups[i] = best;
            size[best]++;
        }

        /** Groups from the largest to the smallest. */
        Integer[] order = IntStream.range(0, k)
            .boxed()
            .sorted(
                Comparator.<Integer>comparingInt(g -> -size[g])
                .thenComparingInt(g -> medoids[g])
            )
        .toArray(Integer[]::new);

        /** New number of each group, and the medoids in the new order. */
        int[] newIndex = new int[k];
        int[] newMedoids = new int[k];
        for (int pos = 0; pos < k; pos++) {
            newIndex[order[pos]] = pos;
            newMedoids[pos] = medoids[order[pos]];
        }
        for (int i = 0; i < n; i++) groups[i] = newIndex[groups[i]];

        return new Result(groups, newMedoids);
    }

    /** Whether x is in v. */
    private static boolean contains(int[] v, int x) {
        return contains(v, v.length, x);
    }

    /** Whether x is among the first {@code until} values of v. */
    private static boolean contains(int[] v, int until, int x) {
        for (int i = 0; i < until; i++) if (v[i] == x) return true;
        return false;
    }
}
