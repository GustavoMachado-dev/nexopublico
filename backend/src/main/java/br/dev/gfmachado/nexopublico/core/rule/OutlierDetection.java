package br.dev.gfmachado.nexopublico.core.rule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Valores incomuns (outliers) dentro de um grupo de comparação, por três métodos à escolha:
 *
 *   MAD        z robusto (Iglewicz e Hoaglin): incomum se 0,6745 × (x − mediana) ÷ MAD > k.
 *              Com MAD zero o z não existe e vale o percentil 90, como na regra "acima do padrão" do site.
 *   IQR        cerca de Tukey: incomum se x > Q3 + k × (Q3 − Q1).
 *   PERCENTIL  incomum se x passa do percentil p (marca sempre cerca de 100 − p % do grupo).
 *
 * Na escala LOG, MAD e IQR são aplicados ao logaritmo dos valores: valores em reais são muito assimétricos
 * (muitos pequenos, poucos enormes), e no log a cauda longa não infla o limite. O percentil não muda com a escala.
 * O critério padrão (MAD, 3,5, escala VALOR) é exatamente a regra "acima do padrão" ({@link SpendingAssessment}).
 *
 * Só valores positivos entram (negativos são estornos). Grupos com menos de {@link #MIN_SAMPLE} valores
 * não são avaliados: os quartis e o MAD de poucos valores não são confiáveis. Só a cauda de cima é avaliada.
 */
public final class OutlierDetection {

    public enum DetectionMethod { MAD, IQR, PERCENTIL }

    public enum Scale { VALOR, LOG }

    public record Criterion(DetectionMethod method, double parameter, Scale scale) {
        /** A regra "acima do padrão" do site. */
        public static final Criterion DEFAULT = new Criterion(DetectionMethod.MAD, 3.5, Scale.VALOR);
    }

    /** Por que um grupo não teve limite calculado, ou como o limite foi obtido. */
    public enum Note {
        /** Menos de {@link #MIN_SAMPLE} valores positivos. */
        AMOSTRA_PEQUENA,
        /** MAD zero: o limite é o percentil 90 (e acima da mediana). */
        MAD_ZERO_USOU_P90
    }

    /**
     * @param limit      Valor a partir do qual (exclusive) um lançamento é incomum; null quando não avaliado.
     * @param above       Lançamentos acima do limite; {@code valorAcima} é a soma deles.
     * @param note  null quando o método se aplicou normalmente.
     */
    public record Summary(int quantity, long min, long q1, long median, long q3, long max, long mad,
                         Long limit, int above, long valueAbove, Note note) {}

    /** Bin do histograma em escala logarítmica: [inicio, fim); {@code acima} conta os valores acima do limite. */
    public record Bin(long start, long end, int total, int above) {}

    public static final int MIN_SAMPLE = 30;
    static final double NORMAL_CONSTANT = 0.6745;

    private OutlierDetection() {}

    public static Summary summarize(long[] values, Criterion criterion) {
        long[] v = Arrays.stream(values).filter(x -> x > 0).sorted().toArray();
        if (v.length == 0) return new Summary(0, 0, 0, 0, 0, 0, 0, null, 0, 0, Note.AMOSTRA_PEQUENA);
        long median = Statistics.median(v);
        long q1 = Statistics.percentile(v, 25);
        long q3 = Statistics.percentile(v, 75);
        long mad = Statistics.mad(v, median);
        long min = v[0], max = v[v.length - 1];
        if (v.length < MIN_SAMPLE) {
            return new Summary(v.length, min, q1, median, q3, max, mad, null, 0, 0, Note.AMOSTRA_PEQUENA);
        }

        Note obs = null;
        long limit;
        switch (criterion.method()) {
            case PERCENTIL -> limit = percentile(v, criterion.parameter());
            case IQR -> limit = criterion.scale() == Scale.LOG
                    ? floor(q3 * Math.pow((double) q3 / q1, criterion.parameter()))
                    : floor(q3 + criterion.parameter() * (q3 - q1));
            default -> {
                double madScale = criterion.scale() == Scale.LOG ? madLog(v) : mad;
                if (madScale == 0) {
                    obs = Note.MAD_ZERO_USOU_P90;
                    limit = Math.max(Statistics.percentile(v, 90), median);
                } else if (criterion.scale() == Scale.LOG) {
                    limit = floor(Math.exp(Math.log(median) + criterion.parameter() * madScale / NORMAL_CONSTANT));
                } else {
                    limit = floor(median + criterion.parameter() * mad / NORMAL_CONSTANT);
                }
            }
        }
        int above = 0;
        long sum = 0;
        for (int i = v.length - 1; i >= 0 && v[i] > limit; i--) {
            above++;
            sum += v[i];
        }
        return new Summary(v.length, min, q1, median, q3, max, mad, limit, above, sum, obs);
    }

    /** Histograma com faixas de largura igual na escala logarítmica, do menor ao maior valor positivo. */
    public static List<Bin> histogram(long[] values, Long limit, int bins) {
        long[] v = Arrays.stream(values).filter(x -> x > 0).sorted().toArray();
        List<Bin> result = new ArrayList<>();
        if (v.length == 0) return result;
        double start = Math.log(v[0]);
        double width = (Math.log(v[v.length - 1]) - start) / bins;
        if (width == 0) {
            result.add(new Bin(v[0], v[0] + 1, v.length, limit != null && v[0] > limit ? v.length : 0));
            return result;
        }
        int[] total = new int[bins];
        int[] above = new int[bins];
        for (long x : v) {
            int i = Math.min(bins - 1, (int) ((Math.log(x) - start) / width));
            total[i]++;
            if (limit != null && x > limit) above[i]++;
        }
        for (int i = 0; i < bins; i++) {
            result.add(new Bin(round(Math.exp(start + i * width)), round(Math.exp(start + (i + 1) * width)),
                    total[i], above[i]));
        }
        return result;
    }

    /** Percentil fracionário (ex.: 99,5) pelo posto mais próximo, como {@link Statistics#percentile}. */
    static long percentile(long[] sorted, double p) {
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.min(sorted.length, Math.max(rank, 1)) - 1];
    }

    /** MAD dos logaritmos. */
    private static double madLog(long[] sorted) {
        double[] logs = Arrays.stream(sorted).mapToDouble(Math::log).toArray();
        double med = medianDouble(logs);
        double[] deviations = Arrays.stream(logs).map(x -> Math.abs(x - med)).sorted().toArray();
        return medianDouble(deviations);
    }

    private static double medianDouble(double[] sorted) {
        int n = sorted.length;
        return n % 2 == 1 ? sorted[n / 2] : (sorted[n / 2 - 1] + sorted[n / 2]) / 2;
    }

    private static long round(double v) {
        return Math.round(v);
    }

    /**
     * Limite inteiro equivalente a um limite real L para valores inteiros: x > L ⇔ x > piso(L). Assim o critério
     * padrão dá exatamente a mesma resposta que {@link SpendingAssessment#aboveNormal}.
     */
    private static long floor(double v) {
        return (long) Math.floor(v);
    }
}
