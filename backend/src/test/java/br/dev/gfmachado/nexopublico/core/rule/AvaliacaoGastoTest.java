package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AvaliacaoGastoTest {

    @Test
    void calcularIgnoraEstornosEZeros() {
        EstatisticaCategoria e = AvaliacaoGasto.calcular(7, new long[]{-500, 0, 100, 200, 300});
        assertThat(e.lancamentos()).isEqualTo(3);
        assertThat(e.mediana()).isEqualTo(200);
        assertThat(e.mad()).isEqualTo(100);
        assertThat(e.p90()).isEqualTo(300);
    }

    @Test
    void zScoreRobusto() {
        // mediana 10.000, MAD 1.000: limite = 10.000 + 3,5 × 1.000 / 0,6745 ≈ 15.189
        EstatisticaCategoria e = new EstatisticaCategoria(1, 100, 10_000, 1_000, 12_000);
        assertThat(AvaliacaoGasto.acimaDoPadrao(15_100, e)).isFalse();
        assertThat(AvaliacaoGasto.acimaDoPadrao(15_300, e)).isTrue();
    }

    @Test
    void madZeroUsaPercentil90() {
        EstatisticaCategoria e = new EstatisticaCategoria(1, 100, 5_000, 0, 5_000);
        assertThat(AvaliacaoGasto.acimaDoPadrao(5_000, e)).isFalse();
        assertThat(AvaliacaoGasto.acimaDoPadrao(5_001, e)).isTrue();
    }

    @Test
    void estornoESemEstatisticaNuncaSaoAcimaDoPadrao() {
        EstatisticaCategoria e = new EstatisticaCategoria(1, 100, 10_000, 1_000, 12_000);
        assertThat(AvaliacaoGasto.acimaDoPadrao(-1_000_000, e)).isFalse();
        assertThat(AvaliacaoGasto.acimaDoPadrao(1_000_000, null)).isFalse();
        assertThat(AvaliacaoGasto.acimaDoPadrao(1_000_000, new EstatisticaCategoria(1, 0, 0, 0, 0))).isFalse();
    }
}
