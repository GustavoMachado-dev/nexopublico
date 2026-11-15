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
        for (int grupo = 0; grupo < 300; grupo++) {
            // Valores assimétricos como os da cota (log-normal), às vezes com muitos repetidos (MAD zero).
            boolean duplicates = grupo % 5 == 0;
            long[] valores = LongStream.range(0, 30 + random.nextInt(400))
                    .map(i -> duplicates && random.nextDouble() < 0.7 ? 5_000
                            : Math.round(Math.exp(8 + 1.5 * random.nextGaussian())))
                    .toArray();
            OutlierDetection.Summary r = OutlierDetection.summarize(valores, Criterion.DEFAULT);
            CategoryStatistics e = SpendingAssessment.calculate(1, valores);

            long expectedValues = Arrays.stream(valores).filter(v -> SpendingAssessment.acimaDoPadrao(v, e)).count();
            assertThat(r.acima()).as("grupo %d", grupo).isEqualTo((int) expectedValues);
            assertThat(Arrays.stream(valores).filter(v -> v > r.limite()).count()).isEqualTo(expectedValues);
        }
    }

    @Test
    void limitsOfEachMethod() {
        long[] v = LongStream.rangeClosed(1, 100).map(i -> i * 100).toArray(); // 100, 200, ..., 10.000

        OutlierDetection.Summary iqr = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.VALOR));
        assertThat(iqr.q1()).isEqualTo(2_500);
        assertThat(iqr.q3()).isEqualTo(7_500);
        assertThat(iqr.limite()).isEqualTo(15_000); // 7.500 + 1,5 × 5.000
        assertThat(iqr.acima()).isZero();

        OutlierDetection.Summary p95 = OutlierDetection.summarize(v, new Criterion(DetectionMethod.PERCENTIL, 95, Scale.VALOR));
        assertThat(p95.limite()).isEqualTo(9_500);
        assertThat(p95.acima()).isEqualTo(5);
        assertThat(p95.valorAcima()).isEqualTo(9_600 + 9_700 + 9_800 + 9_900 + 10_000);

        // No log, o IQR vira uma razão: Q3 × (Q3 ÷ Q1)^k = 7.500 × 3^1,5.
        OutlierDetection.Summary log = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.LOG));
        assertThat(log.limite()).isEqualTo((long) Math.floor(7_500 * Math.pow(3, 1.5)));
    }

    @Test
    void onLinearScaleLongTailBecomesFalseOutlier() {
        // Valores log-normais, como os da cota: muitos pequenos, poucos grandes, sem nenhum extremo de fato.
        Random random = new Random(11);
        long[] v = LongStream.range(0, 5_000).map(i -> Math.round(Math.exp(9 + 1.2 * random.nextGaussian()))).toArray();
        OutlierDetection.Summary valor = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.VALOR));
        OutlierDetection.Summary log = OutlierDetection.summarize(v, new Criterion(DetectionMethod.IQR, 1.5, Scale.LOG));
        // Na escala linear, a cerca de Tukey marca perto de 10% do grupo; no log, só a cauda de fato rara (< 1%).
        assertThat(valor.acima()).isGreaterThan(v.length / 20);
        assertThat(log.acima()).isLessThan(v.length / 100);
    }

    @Test
    void smallGroupIsNotEvaluated() {
        OutlierDetection.Summary r = OutlierDetection.summarize(LongStream.rangeClosed(1, 29).toArray(), Criterion.DEFAULT);
        assertThat(r.limite()).isNull();
        assertThat(r.observacao()).isEqualTo(Note.AMOSTRA_PEQUENA);
        assertThat(r.quantidade()).isEqualTo(29);
    }

    @Test
    void zeroMadUsesPercentile90() {
        long[] v = LongStream.concat(LongStream.generate(() -> 5_000).limit(90), LongStream.rangeClosed(1, 10).map(i -> 10_000 * i)).toArray();
        OutlierDetection.Summary r = OutlierDetection.summarize(v, Criterion.DEFAULT);
        assertThat(r.observacao()).isEqualTo(Note.MAD_ZERO_USOU_P90);
        assertThat(r.limite()).isEqualTo(5_000);
        assertThat(r.acima()).isEqualTo(10);
    }

    @Test
    void logScaleHistogramCountsAllAndFlagsAbove() {
        long[] v = LongStream.rangeClosed(1, 1000).map(i -> i * 10).toArray();
        var bins = OutlierDetection.histograma(v, 9_000L, 12);
        assertThat(bins).hasSize(12);
        assertThat(bins.stream().mapToInt(OutlierDetection.Bin::total).sum()).isEqualTo(1000);
        assertThat(bins.stream().mapToInt(OutlierDetection.Bin::acima).sum()).isEqualTo(100);
        assertThat(bins.getFirst().inicio()).isEqualTo(10);
        assertThat(bins.getLast().fim()).isEqualTo(10_000);
    }
}
