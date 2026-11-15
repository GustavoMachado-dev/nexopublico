package br.dev.gfmachado.nexopublico.core.rule;

/** Operações sobre conjuntos de ids representados como arrays ordenados. */
public final class SortedIdSets {

    private SortedIdSets() {}

    /** Tamanho da interseção de dois arrays ordenados, em O(n + m). */
    public static int intersection(int[] a, int[] b) {
        int i = 0, j = 0, n = 0;
        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                n++;
                i++;
                j++;
            } else if (a[i] < b[j]) {
                i++;
            } else {
                j++;
            }
        }
        return n;
    }

    /** Índice de Jaccard: |A ∩ B| ÷ |A ∪ B|, de 0 (nada em comum) a 1 (iguais). */
    public static double jaccard(int[] a, int[] b) {
        int common = intersection(a, b);
        int union = a.length + b.length - common;
        return union == 0 ? 0 : (double) common / union;
    }
}
