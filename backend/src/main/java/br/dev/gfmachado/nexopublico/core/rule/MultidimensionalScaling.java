package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Random;

/**
 * Escalonamento multidimensional clássico (Torgerson): posiciona n pontos num plano de forma que as
 * distâncias no plano aproximem uma matriz de distâncias dada.
 *
 *   1. B = −½ · J · D² · J, com J = I − (1/n)·11ᵀ (centralização dupla das distâncias ao quadrado)
 *   2. os k maiores autovalores λ e autovetores v de B (iteração de potência com deflação)
 *   3. coordenadas = v · √λ
 *
 * Variância explicada = soma dos k autovalores ÷ traço de B (soma de todos os autovalores); a de cada eixo é o
 * autovalor dele ÷ traço.
 */
public final class MultidimensionalScaling {

    /** @param variances Fração da variação representada por cada eixo, na ordem dos eixos. */
    public record Result(double[][] coordinates, double varianciaExplicada, double[] variances) {}

    private static final int ITERATIONS = 500;
    private static final double TOLERANCE = 1e-10;

    private MultidimensionalScaling() {}

    public static Result classic(double[][] distances, int dimensions) {
        int n = distances.length;
        double[][] b = center(distances);
        double dash = 0;
        for (int i = 0; i < n; i++) dash += b[i][i];

        double[][] coords = new double[n][dimensions];
        double explained = 0;
        double[] eigenvalues = new double[dimensions];
        Random random = new Random(42); // determinístico: o mesmo mapa a cada cálculo
        for (int k = 0; k < dimensions; k++) {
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
            if (lambda <= 0) break;
            explained += lambda;
            eigenvalues[k] = lambda;
            double escala = Math.sqrt(lambda);
            for (int i = 0; i < n; i++) coords[i][k] = v[i] * escala;
            // deflação: remove a componente encontrada para achar a próxima
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) b[i][j] -= lambda * v[i] * v[j];
            }
        }
        double[] variances = new double[dimensions];
        for (int k = 0; k < dimensions; k++) variances[k] = dash <= 0 ? 0 : eigenvalues[k] / dash;
        return new Result(coords, dash <= 0 ? 0 : explained / dash, variances);
    }

    static double[][] center(double[][] d) {
        int n = d.length;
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
        double[][] b = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                b[i][j] = -0.5 * (q[i][j] - rowMean[i] - rowMean[j] + overallMean);
            }
        }
        return b;
    }

    private static double[] multiply(double[][] m, double[] v) {
        double[] r = new double[v.length];
        for (int i = 0; i < m.length; i++) r[i] = product(m[i], v);
        return r;
    }

    private static double product(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += a[i] * b[i];
        return s;
    }

    private static void normalize(double[] v) {
        double norm = Math.sqrt(product(v, v));
        if (norm == 0) return;
        for (int i = 0; i < v.length; i++) v[i] /= norm;
    }
}
