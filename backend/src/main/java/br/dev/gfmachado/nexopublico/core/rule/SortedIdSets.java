package br.dev.gfmachado.nexopublico.core.rule;

/** Operations on sets of ids represented as sorted arrays. */
public final class SortedIdSets {

    private SortedIdSets() {}

    /** Size of the intersection of two sorted arrays, in O(n + m). */
    public static int intersectionSize(int[] a, int[] b) {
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

    /** Jaccard index: |A ∩ B| ÷ |A ∪ B|, from 0 (nothing in common) to 1 (identical). */
    public static double jaccard(int[] a, int[] b) {
        int common = intersectionSize(a, b);
        int union = a.length + b.length - common;
        return union == 0 ? 0 : (double) common / union;
    }
}
