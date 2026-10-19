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
public final class EscalonamentoMultidimensional {

    /** @param variancias Fração da variação representada por cada eixo, na ordem dos eixos. */
    public record Resultado(double[][] coordenadas, double varianciaExplicada, double[] variancias) {}

    private static final int ITERACOES = 500;
    private static final double TOLERANCIA = 1e-10;

    private EscalonamentoMultidimensional() {}

    public static Resultado classico(double[][] distancias, int dimensoes) {
        int n = distancias.length;
        double[][] b = centralizar(distancias);
        double traco = 0;
        for (int i = 0; i < n; i++) traco += b[i][i];

        double[][] coords = new double[n][dimensoes];
        double explicada = 0;
        double[] autovalores = new double[dimensoes];
        Random aleatorio = new Random(42); // determinístico: o mesmo mapa a cada cálculo
        for (int k = 0; k < dimensoes; k++) {
            double[] v = new double[n];
            for (int i = 0; i < n; i++) v[i] = aleatorio.nextDouble() - 0.5;
            normalizar(v);
            double lambda = 0;
            for (int it = 0; it < ITERACOES; it++) {
                double[] w = multiplicar(b, v);
                double novo = produto(v, w);
                normalizar(w);
                boolean convergiu = Math.abs(novo - lambda) < TOLERANCIA * Math.max(1, Math.abs(novo));
                v = w;
                lambda = novo;
                if (convergiu) break;
            }
            if (lambda <= 0) break;
            explicada += lambda;
            autovalores[k] = lambda;
            double escala = Math.sqrt(lambda);
            for (int i = 0; i < n; i++) coords[i][k] = v[i] * escala;
            // deflação: remove a componente encontrada para achar a próxima
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) b[i][j] -= lambda * v[i] * v[j];
            }
        }
        double[] variancias = new double[dimensoes];
        for (int k = 0; k < dimensoes; k++) variancias[k] = traco <= 0 ? 0 : autovalores[k] / traco;
        return new Resultado(coords, traco <= 0 ? 0 : explicada / traco, variancias);
    }

    static double[][] centralizar(double[][] d) {
        int n = d.length;
        double[][] q = new double[n][n];
        double[] mediaLinha = new double[n];
        double mediaTotal = 0;
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                q[i][j] = d[i][j] * d[i][j];
                mediaLinha[i] += q[i][j];
            }
            mediaLinha[i] /= n;
            mediaTotal += mediaLinha[i];
        }
        mediaTotal /= n;
        double[][] b = new double[n][n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < n; j++) {
                b[i][j] = -0.5 * (q[i][j] - mediaLinha[i] - mediaLinha[j] + mediaTotal);
            }
        }
        return b;
    }

    private static double[] multiplicar(double[][] m, double[] v) {
        double[] r = new double[v.length];
        for (int i = 0; i < m.length; i++) r[i] = produto(m[i], v);
        return r;
    }

    private static double produto(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += a[i] * b[i];
        return s;
    }

    private static void normalizar(double[] v) {
        double norma = Math.sqrt(produto(v, v));
        if (norma == 0) return;
        for (int i = 0; i < v.length; i++) v[i] /= norma;
    }
}
