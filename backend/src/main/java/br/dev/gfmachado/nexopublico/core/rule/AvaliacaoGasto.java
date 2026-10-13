package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.Despesa;
import br.dev.gfmachado.nexopublico.core.model.DespesaAvaliada;
import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * Regra "acima do padrão da categoria" (z-score robusto, Iglewicz e Hoaglin):
 *
 *   z = 0,6745 × (valor − mediana) ÷ MAD      acima do padrão quando z > 3,5
 *
 * Quando o MAD é zero (mais da metade dos lançamentos tem o mesmo valor), o z não existe; nesse caso
 * o lançamento é acima do padrão se passar do percentil 90 e da mediana.
 * Só lançamentos positivos são avaliados: negativos são estornos.
 */
public final class AvaliacaoGasto {

    static final double CONSTANTE_NORMAL = 0.6745;
    static final double LIMITE_Z = 3.5;

    private AvaliacaoGasto() {}

    /** Calcula a estatística de uma categoria a partir dos valores do ano. Ignora valores não positivos. */
    public static EstatisticaCategoria calcular(int tipoDespesaId, long[] valores) {
        long[] positivos = Arrays.stream(valores).filter(v -> v > 0).sorted().toArray();
        if (positivos.length == 0) return new EstatisticaCategoria(tipoDespesaId, 0, 0, 0, 0);
        long mediana = Estatistica.mediana(positivos);
        return new EstatisticaCategoria(
                tipoDespesaId,
                positivos.length,
                mediana,
                Estatistica.mad(positivos, mediana),
                Estatistica.percentil(positivos, 90));
    }

    public static boolean acimaDoPadrao(long valor, EstatisticaCategoria estatistica) {
        if (estatistica == null || estatistica.lancamentos() == 0 || valor <= 0) return false;
        if (estatistica.mad() == 0) {
            return valor > estatistica.p90() && valor > estatistica.mediana();
        }
        double z = CONSTANTE_NORMAL * (valor - estatistica.mediana()) / estatistica.mad();
        return z > LIMITE_Z;
    }

    /** Avalia cada lançamento contra a estatística da sua categoria. */
    public static List<DespesaAvaliada> avaliar(List<Despesa> despesas, Map<Integer, EstatisticaCategoria> porCategoria) {
        return despesas.stream()
                .map(d -> new DespesaAvaliada(d, acimaDoPadrao(d.valorLiquido(), porCategoria.get(d.tipoDespesaId()))))
                .toList();
    }
}
