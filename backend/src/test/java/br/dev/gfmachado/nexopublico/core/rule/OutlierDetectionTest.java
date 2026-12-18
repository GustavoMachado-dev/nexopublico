package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection.Criterion;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection.Scale;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection.DetectionMethod;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection.Note;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class OutlierDetectionTest {

    @Test
    void defaultCriterionFlagsSameEntriesAsSiteRule() {
        Random random = new Random(7);
        for (int group = 0; group < 300; group++) {
            // Skewed values like the allowance's (log-normal), sometimes with many repeats (zero MAD).
            boolean duplicates = group % 5 == 0;
            long[] values = LongStream.range(0, 30 + random.nextInt(400))
                    .map(i -> duplicates && random.nextDouble() < 0.7 ? 5_000
                            : Math.round(Math.exp(8 + 1.5 * random.nextGaussian())))
                    .toArray();
            OutlierDetection.Summary r = OutlierDetection.summarize(values, Criterion.DEFAULT);
            CategoryStatistics e = SpendingAssessment.calculate(1, values);

            long expectedValues = Arrays.stream(values).filter(v -> SpendingAssessment.aboveNormal(v, e)).count();
            assertThat(r.above()).as("grupo %d", group).isEqualTo((int) expectedValues);
            assertThat(Arrays.stream(values).filter(v -> v > r.limit()).count()).isEqualTo(expectedValues);
        }
    }

    @Test
    void limitsOfEachMethod() {
        // 100, 200, ..., 10,000
        long[] v = LongStream.rangeClosed(1, 100).map(i -> i * 100).toArray();

        OutlierDetection.Summary iqr = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.VALUE));
        assertThat(iqr.q1()).isEqualTo(2_500);
        assertThat(iqr.q3()).isEqualTo(7_500);
        // 7,500 + 1.5 × 5,000
        assertThat(iqr.limit()).isEqualTo(15_000);
        assertThat(iqr.above()).isZero();

        OutlierDetection.Summary p95 = OutlierDetection.summarize(v, new Criterion(DetectionMethod.PERCENTILE, 95, Scale.VALUE));
        assertThat(p95.limit()).isEqualTo(9_500);
        assertThat(p95.above()).isEqualTo(5);
        assertThat(p95.valueAbove()).isEqualTo(9_600 + 9_700 + 9_800 + 9_900 + 10_000);

        // On the log scale, the IQR becomes a ratio: Q3 × (Q3 ÷ Q1)^k = 7,500 × 3^1.5.
        OutlierDetection.Summary log = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.LOG));
        assertThat(log.limit()).isEqualTo((long) Math.floor(7_500 * Math.pow(3, 1.5)));
    }

    @Test
    void onLinearScaleLongTailBecomesFalseOutlier() {
        // Log-normal values, like the allowance's: many small, few large, with no actual extreme.
        Random random = new Random(11);
        long[] v = LongStream.range(0, 5_000).map(i -> Math.round(Math.exp(9 + 1.2 * random.nextGaussian()))).toArray();
        OutlierDetection.Summary value = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.VALUE));
        OutlierDetection.Summary log = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.LOG));
        // On the linear scale, Tukey's fence flags about 10% of the group; on the log scale, only the truly rare
        // tail (< 1%).
        assertThat(value.above()).isGreaterThan(v.length / 20);
        assertThat(log.above()).isLessThan(v.length / 100);
    }

    @Test
    void madOnLogScaleIsARatioAroundTheMedian() {
        // Powers of two: the logarithms are 1·ln 2 … n·ln 2, so the MAD of the logarithms is exactly 8·ln 2 for
        // both 31 values (odd count, middle deviation) and 32 values (even count, mean of the two middle ones).
        double ratio = Math.pow(2, 8 / OutlierDetection.NORMAL_CONSTANT);
        Criterion madLog = new Criterion(DetectionMethod.MAD, 1, Scale.LOG);

        long[] odd = LongStream.rangeClosed(1, 31).map(i -> 1L << i).toArray();
        OutlierDetection.Summary r = OutlierDetection.summarize(odd, madLog);
        assertThat(r.median()).isEqualTo(1L << 16);
        assertThat(r.limit()).isBetween((long) (65_536 * ratio) - 1, (long) (65_536 * ratio) + 1);
        assertThat(r.above()).isEqualTo(4);
        assertThat(r.note()).isNull();

        long[] even = LongStream.rangeClosed(1, 32).map(i -> 1L << i).toArray();
        OutlierDetection.Summary e = OutlierDetection.summarize(even, madLog);
        // The median of the values (98,304) is the center; only the spread comes from the logarithms.
        assertThat(e.median()).isEqualTo(98_304);
        assertThat(e.limit()).isBetween((long) (98_304 * ratio) - 1, (long) (98_304 * ratio) + 1);
        assertThat(e.above()).isEqualTo(4);
    }

    @Test
    void madOnLogScaleIgnoresLongTailAndFallsBackWhenZero() {
        Random random = new Random(11);
        long[] v = LongStream.range(0, 5_000).map(i -> Math.round(Math.exp(9 + 1.2 * random.nextGaussian()))).toArray();
        OutlierDetection.Summary value = OutlierDetection.summarize(v, new Criterion(DetectionMethod.MAD, 3.5, Scale.VALUE));
        OutlierDetection.Summary log = OutlierDetection.summarize(v, new Criterion(DetectionMethod.MAD, 3.5, Scale.LOG));
        assertThat(value.above()).isGreaterThan(v.length / 20);
        assertThat(log.above()).isLessThan(v.length / 100);

        // Most values equal: the MAD of the logarithms is zero, as on the value scale.
        long[] repeated = LongStream.concat(LongStream.generate(() -> 5_000).limit(90), LongStream.rangeClosed(1, 10).map(i -> 10_000 * i)).toArray();
        OutlierDetection.Summary zero = OutlierDetection.summarize(repeated, new Criterion(DetectionMethod.MAD, 3.5, Scale.LOG));
        assertThat(zero.note()).isEqualTo(Note.MAD_ZERO_USED_P90);
        assertThat(zero.limit()).isEqualTo(5_000);
        assertThat(zero.above()).isEqualTo(10);
    }

    @Test
    void smallGroupIsNotEvaluated() {
        OutlierDetection.Summary r = OutlierDetection.summarize(LongStream.rangeClosed(1, 29).toArray(), Criterion.DEFAULT);
        assertThat(r.limit()).isNull();
        assertThat(r.note()).isEqualTo(Note.SMALL_SAMPLE);
        assertThat(r.quantity()).isEqualTo(29);
    }

    @Test
    void zeroMadUsesPercentile90() {
        long[] v = LongStream.concat(LongStream.generate(() -> 5_000).limit(90), LongStream.rangeClosed(1, 10).map(i -> 10_000 * i)).toArray();
        OutlierDetection.Summary r = OutlierDetection.summarize(v, Criterion.DEFAULT);
        assertThat(r.note()).isEqualTo(Note.MAD_ZERO_USED_P90);
        assertThat(r.limit()).isEqualTo(5_000);
        assertThat(r.above()).isEqualTo(10);
    }

    @Test
    void logScaleHistogramCountsAllAndFlagsAbove() {
        long[] v = LongStream.rangeClosed(1, 1000).map(i -> i * 10).toArray();
        var bins = OutlierDetection.histogram(v, 9_000L, 12);
        assertThat(bins).hasSize(12);
        assertThat(bins.stream().mapToInt(OutlierDetection.Bin::total).sum()).isEqualTo(1000);
        assertThat(bins.stream().mapToInt(OutlierDetection.Bin::above).sum()).isEqualTo(100);
        assertThat(bins.getFirst().start()).isEqualTo(10);
        assertThat(bins.getLast().end()).isEqualTo(10_000);
    }
}
