package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers.Criterio;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers.Escala;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers.Metodo;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers.Observacao;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Random;
import java.util.stream.LongStream;

import static org.assertj.core.api.Assertions.assertThat;

class DeteccaoOutliersTest {

    @Test
    void criterioPadraoMarcaOsMesmosLancamentosQueARegraDoSite() {
        Random aleatorio = new Random(7);
        for (int grupo = 0; grupo < 300; grupo++) {
            // Valores assimétricos como os da cota (log-normal), às vezes com muitos repetidos (MAD zero).
            boolean repetidos = grupo % 5 == 0;
            long[] valores = LongStream.range(0, 30 + aleatorio.nextInt(400))
                    .map(i -> repetidos && aleatorio.nextDouble() < 0.7 ? 5_000
                            : Math.round(Math.exp(8 + 1.5 * aleatorio.nextGaussian())))
                    .toArray();
            DeteccaoOutliers.Resumo r = DeteccaoOutliers.resumir(valores, Criterio.PADRAO);
            EstatisticaCategoria e = AvaliacaoGasto.calcular(1, valores);

            long esperados = Arrays.stream(valores).filter(v -> AvaliacaoGasto.acimaDoPadrao(v, e)).count();
            assertThat(r.acima()).as("grupo %d", grupo).isEqualTo((int) esperados);
            assertThat(Arrays.stream(valores).filter(v -> v > r.limite()).count()).isEqualTo(esperados);
        }
    }

    @Test
    void limitesDeCadaMetodo() {
        long[] v = LongStream.rangeClosed(1, 100).map(i -> i * 100).toArray(); // 100, 200, ..., 10.000

        DeteccaoOutliers.Resumo iqr = DeteccaoOutliers.resumir(v, new Criterio(Metodo.IQR, 1.5, Escala.VALOR));
        assertThat(iqr.q1()).isEqualTo(2_500);
        assertThat(iqr.q3()).isEqualTo(7_500);
        assertThat(iqr.limite()).isEqualTo(15_000); // 7.500 + 1,5 × 5.000
        assertThat(iqr.acima()).isZero();

        DeteccaoOutliers.Resumo p95 = DeteccaoOutliers.resumir(v, new Criterio(Metodo.PERCENTIL, 95, Escala.VALOR));
        assertThat(p95.limite()).isEqualTo(9_500);
        assertThat(p95.acima()).isEqualTo(5);
        assertThat(p95.valorAcima()).isEqualTo(9_600 + 9_700 + 9_800 + 9_900 + 10_000);

        // No log, o IQR vira uma razão: Q3 × (Q3 ÷ Q1)^k = 7.500 × 3^1,5.
        DeteccaoOutliers.Resumo log = DeteccaoOutliers.resumir(v, new Criterio(Metodo.IQR, 1.5, Escala.LOG));
        assertThat(log.limite()).isEqualTo((long) Math.floor(7_500 * Math.pow(3, 1.5)));
    }

    @Test
    void naEscalaLinearACaudaLongaViraFalsoOutlier() {
        // Valores log-normais, como os da cota: muitos pequenos, poucos grandes, sem nenhum extremo de fato.
        Random aleatorio = new Random(11);
        long[] v = LongStream.range(0, 5_000).map(i -> Math.round(Math.exp(9 + 1.2 * aleatorio.nextGaussian()))).toArray();
        DeteccaoOutliers.Resumo valor = DeteccaoOutliers.resumir(v, new Criterio(Metodo.IQR, 1.5, Escala.VALOR));
        DeteccaoOutliers.Resumo log = DeteccaoOutliers.resumir(v, new Criterio(Metodo.IQR, 1.5, Escala.LOG));
        // Na escala linear, a cerca de Tukey marca perto de 10% do grupo; no log, só a cauda de fato rara (< 1%).
        assertThat(valor.acima()).isGreaterThan(v.length / 20);
        assertThat(log.acima()).isLessThan(v.length / 100);
    }

    @Test
    void grupoPequenoNaoEAvaliado() {
        DeteccaoOutliers.Resumo r = DeteccaoOutliers.resumir(LongStream.rangeClosed(1, 29).toArray(), Criterio.PADRAO);
        assertThat(r.limite()).isNull();
        assertThat(r.observacao()).isEqualTo(Observacao.AMOSTRA_PEQUENA);
        assertThat(r.quantidade()).isEqualTo(29);
    }

    @Test
    void madZeroUsaOPercentil90() {
        long[] v = LongStream.concat(LongStream.generate(() -> 5_000).limit(90), LongStream.rangeClosed(1, 10).map(i -> 10_000 * i)).toArray();
        DeteccaoOutliers.Resumo r = DeteccaoOutliers.resumir(v, Criterio.PADRAO);
        assertThat(r.observacao()).isEqualTo(Observacao.MAD_ZERO_USOU_P90);
        assertThat(r.limite()).isEqualTo(5_000);
        assertThat(r.acima()).isEqualTo(10);
    }

    @Test
    void histogramaEmEscalaLogContaTodosEMarcaOsAcima() {
        long[] v = LongStream.rangeClosed(1, 1000).map(i -> i * 10).toArray();
        var faixas = DeteccaoOutliers.histograma(v, 9_000L, 12);
        assertThat(faixas).hasSize(12);
        assertThat(faixas.stream().mapToInt(DeteccaoOutliers.Faixa::total).sum()).isEqualTo(1000);
        assertThat(faixas.stream().mapToInt(DeteccaoOutliers.Faixa::acima).sum()).isEqualTo(100);
        assertThat(faixas.getFirst().inicio()).isEqualTo(10);
        assertThat(faixas.getLast().fim()).isEqualTo(10_000);
    }
}
