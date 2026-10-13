package br.dev.gfmachado.nexopublico.core.rule;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EstatisticaTest {

    @Test
    void medianaComQuantidadeImparEPar() {
        assertThat(Estatistica.mediana(new long[]{1, 3, 9})).isEqualTo(3);
        assertThat(Estatistica.mediana(new long[]{1, 3, 9, 11})).isEqualTo(6);
    }

    @Test
    void madIgnoraOExtremo() {
        long[] valores = {10, 11, 12, 13, 1_000};
        long mediana = Estatistica.mediana(valores);
        // desvios: 2, 1, 0, 1, 988 -> ordenados 0, 1, 1, 2, 988 -> mediana 1
        assertThat(Estatistica.mad(valores, mediana)).isEqualTo(1);
    }

    @Test
    void percentilPeloPostoMaisProximo() {
        long[] valores = {10, 20, 30, 40, 50, 60, 70, 80, 90, 100};
        assertThat(Estatistica.percentil(valores, 90)).isEqualTo(90);
        assertThat(Estatistica.percentil(valores, 100)).isEqualTo(100);
        assertThat(Estatistica.percentil(valores, 0)).isEqualTo(10);
    }

    @Test
    void semValoresFalha() {
        assertThatThrownBy(() -> Estatistica.mediana(new long[0])).isInstanceOf(IllegalArgumentException.class);
    }
}
