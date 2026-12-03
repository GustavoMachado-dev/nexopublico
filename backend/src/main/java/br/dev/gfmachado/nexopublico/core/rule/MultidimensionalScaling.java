package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Random;

/**
 * Classical multidimensional scaling (Torgerson): places n points on a plane so that the distances on the
 * plane approximate a given distance matrix.
 *
 *   1. B = −½ · J · D² · J, with J = I − (1/n)·11ᵀ (double centering of the squared distances)
 *   2. the k largest eigenvalues λ and eigenvectors v of B (power iteration with deflation)
 *   3. coordinates = v · √λ
 *
 * Explained variance = sum of the k eigenvalues ÷ trace of B (sum of all eigenvalues); each axis's share is its
 * eigenvalue ÷ trace.
 */
public final class MultidimensionalScaling {

    /** @param variances Fraction of the variation represented by each axis, in axis order. */
    public record Result(double[][] coordinates, double explainedVariance, double[] variances) {}

    private static final int ITERATIONS = 500;
    private static final double TOLERANCE = 1e-10;

    private MultidimensionalScaling() {}

    /** Coordinates on {@code dimensions} axes that approximate the distances, with the variance each axis explains. */
    public static Result classic(double[][] distances, int dimensions) {
        int n = distances.length;
        double[][] b = center(distances);

        /** Trace of B: the sum of all its eigenvalues. */
        double dash = 0;
        for (int i = 0; i < n; i++) dash += b[i][i];

        double[][] coords = new double[n][dimensions];
        double explained = 0;
        double[] eigenvalues = new double[dimensions];

        /** Deterministic: the same map on every calculation. */
        Random random = new Random(42);

        for (int k = 0; k < dimensions; k++) {
            /** Power iteration from a random vector: the largest remaining eigenvalue and its eigenvector. */
            double[] v = new double[n];
            for (int i = 0; i < n; i++) v[i] = random.nextDouble() - 0.5;
            normalize(v);
            double lambda = 0;
            for (int it = 0; it < ITERATIONS; it++) {
                double[] w = multiply(b, v);
                double newValue = product(v, w);
                normalize(w);
                boolean converged = Math.abs(newValue - lambda) < TOLERANCE * Math.max(1, Math.abs(newValue));
                v = w;
                lambda = newValue;
                if (converged) break;
            }

            /** No positive eigenvalue left: the remaining axes stay at zero. */
            if (lambda <= 0) break;

            /** Coordinates on axis k: eigenvector × √λ. */
            explained += lambda;
            eigenvalues[k] = lambda;
            double scale = Math.sqrt(lambda);
            for (int i = 0; i < n; i++) coords[i][k] = v[i] * scale;

            /** Deflation: removes the component just found so the next one can be found. */
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) b[i][j] -= lambda * v[i] * v[j];
            }
        }

        /** Share of each axis: its eigenvalue ÷ trace. */
        double[] variances = new double[dimensions];
        for (int k = 0; k < dimensions; k++) variances[k] = dash <= 0 ? 0 : eigenvalues[k] / dash;

        return new Result(coords, dash <= 0 ? 0 : explained / dash, variances);
    }

    /** Double centering of the squared distances: B = −½ · J · D² · J. */
    static double[][] center(double[][] d) {
        int n = d.length;

        /** Squared distances, the mean of each row and the overall mean. */
        double[][] q = new double[n][n];
        double[] rowMean = new double[n];
        double overallMean = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                q[i][j] = d[i][j] * d[i][j];
                rowMean[i] += q[i][j];
            }
            rowMean[i] /= n;
            overallMean += rowMean[i];
        }
        overallMean /= n;

        /** Each squared distance minus its row and column means, plus the overall mean, times −½. */
        double[][] b = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                b[i][j] = -0.5 * (q[i][j] - rowMean[i] - rowMean[j] + overallMean);
            }
        }
        return b;
    }

    /** Matrix × vector. */
    private static double[] multiply(double[][] m, double[] v) {
        double[] r = new double[v.length];
        for (int i = 0; i < m.length; i++) r[i] = product(m[i], v);
        return r;
    }

    /** Dot product. */
    private static double product(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += a[i] * b[i];
        return s;
    }

    /** Scales v to unit length, in place; a zero vector stays as it is. */
    private static void normalize(double[] v) {
        double norm = Math.sqrt(product(v, v));
        if (norm == 0) return;
        for (int i = 0; i < v.length; i++) v[i] /= norm;
    }
}
