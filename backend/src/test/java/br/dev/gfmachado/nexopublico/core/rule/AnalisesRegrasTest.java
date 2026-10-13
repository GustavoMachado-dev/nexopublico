package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta.VotoBinario;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class AnalisesRegrasTest {

    @Test
    void concordanciaPorBitsets() {
        // 70 votações (atravessa a fronteira de 64 bits de um long)
        List<VotoBinario> votos = new ArrayList<>();
        for (int v = 0; v < 70; v++) {
            votos.add(new VotoBinario(1, v, true));
            votos.add(new VotoBinario(2, v, v < 35));          // concorda com 1 em metade
            if (v % 2 == 0) votos.add(new VotoBinario(3, v, true)); // só vota nas pares
        }
        MatrizConcordancia m = MatrizConcordancia.de(votos);
        int a = m.indiceDe(1), b = m.indiceDe(2), c = m.indiceDe(3);

        assertThat(m.votacoes()).isEqualTo(70);
        assertThat(m.votos(c)).isEqualTo(35);
        assertThat(m.emComum(a, b)).isEqualTo(70);
        assertThat(m.concordancia(a, b, 1)).isEqualTo(0.5);
        assertThat(m.emComum(a, c)).isEqualTo(35);
        assertThat(m.concordancia(a, c, 1)).isEqualTo(1.0);
        assertThat(m.concordancia(a, c, 36)).isNaN();
    }

    @Test
    void escalonamentoReconstroiDistanciasDePontosNoPlano() {
        double[][] pontos = {{0, 0}, {3, 0}, {0, 4}, {3, 4}, {1.5, 2}};
        int n = pontos.length;
        double[][] d = new double[n][n];
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++)
                d[i][j] = Math.hypot(pontos[i][0] - pontos[j][0], pontos[i][1] - pontos[j][1]);

        EscalonamentoMultidimensional.Resultado r = EscalonamentoMultidimensional.classico(d, 2);

        assertThat(r.varianciaExplicada()).isCloseTo(1.0, within(1e-6));
        for (int i = 0; i < n; i++)
            for (int j = 0; j < n; j++) {
                double[] p = r.coordenadas()[i], q = r.coordenadas()[j];
                assertThat(Math.hypot(p[0] - q[0], p[1] - q[1])).isCloseTo(d[i][j], within(1e-6));
            }
    }

    @Test
    void jaccardERice() {
        assertThat(Conjuntos.intersecao(new int[]{1, 2, 3, 5}, new int[]{2, 3, 4, 5})).isEqualTo(3);
        assertThat(Conjuntos.jaccard(new int[]{1, 2, 3, 5}, new int[]{2, 3, 4, 5})).isEqualTo(0.6);
        assertThat(Coesao.rice(90, 10)).isEqualTo(0.8);
        assertThat(Coesao.rice(50, 50)).isEqualTo(0.0);
        assertThat(Coesao.rice(0, 0)).isNull();
    }
}
