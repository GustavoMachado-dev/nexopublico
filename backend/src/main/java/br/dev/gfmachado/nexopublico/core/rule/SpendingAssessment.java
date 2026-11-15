package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;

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
public final class SpendingAssessment {

    static final double NORMAL_CONSTANT = 0.6745;
    static final double Z_LIMIT = 3.5;

    private SpendingAssessment() {}

    /** Calcula a estatística de uma categoria a partir dos valores do ano. Ignora valores não positivos. */
    public static CategoryStatistics calculate(int expenseKindId, long[] valores) {
        long[] positives = Arrays.stream(valores).filter(v -> v > 0).sorted().toArray();
        if (positives.length == 0) return new CategoryStatistics(expenseKindId, 0, 0, 0, 0);
        long mediana = Statistics.mediana(positives);
        return new CategoryStatistics(
                expenseKindId,
                positives.length,
                mediana,
                Statistics.mad(positives, mediana),
                Statistics.percentile(positives, 90));
    }

    public static boolean acimaDoPadrao(long valor, CategoryStatistics statistic) {
        if (statistic == null || statistic.lancamentos() == 0 || valor <= 0) return false;
        if (statistic.mad() == 0) {
            return valor > statistic.p90() && valor > statistic.mediana();
        }
        double z = NORMAL_CONSTANT * (valor - statistic.mediana()) / statistic.mad();
        return z > Z_LIMIT;
    }

    /** Avalia cada lançamento contra a estatística da sua categoria. */
    public static List<AssessedExpense> evaluate(List<Expense> despesas, Map<Integer, CategoryStatistics> porCategoria) {
        return despesas.stream()
                .map(d -> new AssessedExpense(d, acimaDoPadrao(d.valorLiquido(), porCategoria.get(d.expenseKindId()))))
                .toList();
    }
}
