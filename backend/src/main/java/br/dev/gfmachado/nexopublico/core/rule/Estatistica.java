package br.dev.gfmachado.nexopublico.core.rule;

import java.util.Arrays;

/**
 * Estatísticas robustas sobre valores inteiros (centavos).
 * Mediana e MAD não são distorcidos pelos próprios extremos, ao contrário de média e desvio padrão.
 */
public final class Estatistica {

    private Estatistica() {}

    /** Mediana de valores já ordenados. Com quantidade par, média dos dois centrais (arredondada para baixo). */
    public static long mediana(long[] ordenados) {
        exigirNaoVazio(ordenados);
        int n = ordenados.length;
        return n % 2 == 1
                ? ordenados[n / 2]
                : Math.floorDiv(ordenados[n / 2 - 1] + ordenados[n / 2], 2);
    }

    /** Desvio absoluto mediano: mediana de |x - mediana|. */
    public static long mad(long[] ordenados, long mediana) {
        exigirNaoVazio(ordenados);
        long[] desvios = new long[ordenados.length];
        for (int i = 0; i < ordenados.length; i++) desvios[i] = Math.abs(ordenados[i] - mediana);
        Arrays.sort(desvios);
        return mediana(desvios);
    }

    /** Percentil pelo método do posto mais próximo (sempre um valor observado). */
    public static long percentil(long[] ordenados, int p) {
        exigirNaoVazio(ordenados);
        if (p < 0 || p > 100) throw new IllegalArgumentException("Percentil fora de 0..100: " + p);
        int posto = (int) Math.ceil(p / 100.0 * ordenados.length);
        return ordenados[Math.max(posto, 1) - 1];
    }

    private static void exigirNaoVazio(long[] valores) {
        if (valores.length == 0) throw new IllegalArgumentException("Sem valores");
    }
}
