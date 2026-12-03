package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import com.fasterxml.jackson.annotation.JsonValue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Unusual values (outliers) within a comparison group, using one of three methods:
 *
 *   MAD        robust z (Iglewicz and Hoaglin): unusual if 0.6745 × (x − median) ÷ MAD > k.
 *              With a zero MAD the z does not exist and the 90th percentile applies, as in the site's
 *              "acima do padrão" (above the category baseline) rule.
 *   IQR        Tukey fence: unusual if x > Q3 + k × (Q3 − Q1).
 *   PERCENTILE unusual if x exceeds the p-th percentile (always flags about 100 − p % of the group).
 *
 * On the LOG scale, MAD and IQR are applied to the logarithm of the values: amounts in reais are highly skewed
 * (many small, few huge), and in log space the long tail does not inflate the threshold. The percentile does not
 * change with the scale. The default criterion (MAD, 3.5, VALUE scale) is exactly the "acima do padrão" rule
 * ({@link SpendingAssessment}).
 *
 * Only positive values are considered (negatives are reversals). Groups with fewer than {@link #MIN_SAMPLE} values
 * are not assessed: the quartiles and MAD of few values are unreliable. Only the upper tail is assessed.
 */
public final class OutlierDetection {

    public enum DetectionMethod implements CodedEnum {
        MAD("MAD"), IQR("IQR"), PERCENTILE("PERCENTIL");

        private final String code;

        DetectionMethod(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static DetectionMethod fromCode(String code) { return CodedEnum.fromCode(DetectionMethod.class, code); }
    }

    public enum Scale implements CodedEnum {
        VALUE("VALOR"), LOG("LOG");

        private final String code;

        Scale(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Scale fromCode(String code) { return CodedEnum.fromCode(Scale.class, code); }
    }

    public record Criterion(DetectionMethod method, double parameter, Scale scale) {
        /** The site's "acima do padrão" (above the category baseline) rule. */
        public static final Criterion DEFAULT = new Criterion(DetectionMethod.MAD, 3.5, Scale.VALUE);
    }

    /** Why a group had no threshold calculated, or how the threshold was obtained. */
    public enum Note implements CodedEnum {
        /** Fewer than {@link #MIN_SAMPLE} positive values. */
        SMALL_SAMPLE("AMOSTRA_PEQUENA"),
        /** Zero MAD: the threshold is the 90th percentile (and above the median). */
        MAD_ZERO_USED_P90("MAD_ZERO_USOU_P90");

        private final String code;

        Note(String code) { this.code = code; }

        /** Stored or published code: part of the contract, independent of the constant's name. */
        @JsonValue @Override public String code() { return code; }
        @Override public String toString() { return code; }
        public static Note fromCode(String code) { return CodedEnum.fromCode(Note.class, code); }
    }

    /**
     * @param limit      Value above which (exclusive) an expense entry is unusual; null when not assessed.
     * @param above       Expense entries above the threshold; {@code valueAbove} is their sum.
     * @param note  null when the method applied normally.
     */
    public record Summary(int quantity, long min, long q1, long median, long q3, long max, long mad,
                         Long limit, int above, long valueAbove, Note note) {}

    /** Histogram bin on a logarithmic scale: [start, end); {@code above} counts the values above the threshold. */
    public record Bin(long start, long end, int total, int above) {}

    public static final int MIN_SAMPLE = 30;
    static final double NORMAL_CONSTANT = 0.6745;

    private OutlierDetection() {}

    /** Statistics of the group's positive values and the criterion's threshold, with the entries above it. */
    public static Summary summarize(long[] values, Criterion criterion) {
        /** Positive values only, sorted. */
        long[] v = Arrays.stream(values)
            .filter(x -> x > 0)
            .sorted()
        .toArray();

        if (v.length == 0) return new Summary(0, 0, 0, 0, 0, 0, 0, null, 0, 0, Note.SMALL_SAMPLE);

        /** Robust statistics of the group. */
        long median = Statistics.median(v);
        long q1 = Statistics.percentile(v, 25);
        long q3 = Statistics.percentile(v, 75);
        long mad = Statistics.mad(v, median);
        long min = v[0], max = v[v.length - 1];

        /** Too few values: the statistics are published, but no threshold. */
        if (v.length < MIN_SAMPLE) {
            return new Summary(v.length, min, q1, median, q3, max, mad, null, 0, 0, Note.SMALL_SAMPLE);
        }

        /** Threshold according to the method and the scale. */
        Note obs = null;
        long limit;
        switch (criterion.method()) {
            case PERCENTILE -> limit = percentile(v, criterion.parameter());
            case IQR -> limit = criterion.scale() == Scale.LOG
                    ? floor(q3 * Math.pow((double) q3 / q1, criterion.parameter()))
                    : floor(q3 + criterion.parameter() * (q3 - q1));
            default -> {
                double madScale = criterion.scale() == Scale.LOG ? madLog(v) : mad;
                if (madScale == 0) {
                    obs = Note.MAD_ZERO_USED_P90;
                    limit = Math.max(Statistics.percentile(v, 90), median);
                } else if (criterion.scale() == Scale.LOG) {
                    limit = floor(Math.exp(Math.log(median) + criterion.parameter() * madScale / NORMAL_CONSTANT));
                } else {
                    limit = floor(median + criterion.parameter() * mad / NORMAL_CONSTANT);
                }
            }
        }

        /** Entries above the threshold: the values are sorted, so they are counted from the top. */
        int above = 0;
        long sum = 0;
        for (int i = v.length - 1; i >= 0 && v[i] > limit; i--) {
            above++;
            sum += v[i];
        }

        return new Summary(v.length, min, q1, median, q3, max, mad, limit, above, sum, obs);
    }

    /** Histogram with equal-width bins on a logarithmic scale, from the smallest to the largest positive value. */
    public static List<Bin> histogram(long[] values, Long limit, int bins) {
        /** Positive values only, sorted. */
        long[] v = Arrays.stream(values)
            .filter(x -> x > 0)
            .sorted()
        .toArray();

        List<Bin> result = new ArrayList<>();
        if (v.length == 0) return result;

        /** Equal-width bins between the logarithms of the smallest and the largest value. */
        double start = Math.log(v[0]);
        double width = (Math.log(v[v.length - 1]) - start) / bins;

        /** All values equal: a single bin. */
        if (width == 0) {
            result.add(new Bin(v[0], v[0] + 1, v.length, limit != null && v[0] > limit ? v.length : 0));
            return result;
        }

        /** Values in each bin, and how many of them are above the threshold. */
        int[] total = new int[bins];
        int[] above = new int[bins];
        for (long x : v) {
            int i = Math.min(bins - 1, (int) ((Math.log(x) - start) / width));
            total[i]++;
            if (limit != null && x > limit) above[i]++;
        }

        /** Bin bounds back on the value scale. */
        for (int i = 0; i < bins; i++) {
            result.add(new Bin(round(Math.exp(start + i * width)), round(Math.exp(start + (i + 1) * width)),
                    total[i], above[i]));
        }

        return result;
    }

    /** Fractional percentile (e.g. 99.5) by the nearest-rank method, like {@link Statistics#percentile}. */
    static long percentile(long[] sorted, double p) {
        int rank = (int) Math.ceil(p / 100.0 * sorted.length);
        return sorted[Math.min(sorted.length, Math.max(rank, 1)) - 1];
    }

    /** MAD of the logarithms. */
    private static double madLog(long[] sorted) {
        /** Logarithms of the values (already sorted). */
        double[] logs = Arrays.stream(sorted)
            .mapToDouble(Math::log)
        .toArray();

        double med = medianDouble(logs);

        /** Absolute deviations of the logarithms from their median, sorted. */
        double[] deviations = Arrays.stream(logs)
            .map(x -> Math.abs(x - med))
            .sorted()
        .toArray();

        return medianDouble(deviations);
    }

    /** Median of already sorted values; with an even count, the mean of the two middle ones. */
    private static double medianDouble(double[] sorted) {
        int n = sorted.length;
        return n % 2 == 1 ? sorted[n / 2] : (sorted[n / 2 - 1] + sorted[n / 2]) / 2;
    }

    /** Rounds to the nearest integer. */
    private static long round(double v) {
        return Math.round(v);
    }

    /**
     * Integer threshold equivalent to a real threshold L for integer values: x > L ⇔ x > floor(L). This way the
     * default criterion gives exactly the same answer as {@link SpendingAssessment#aboveNormal}.
     */
    private static long floor(double v) {
        return (long) Math.floor(v);
    }
}
