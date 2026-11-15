package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;

import java.util.Collection;
import java.util.Map;
import java.util.OptionalLong;

/** Tabelas do esquema leitura ligadas a gastos. */
public interface SpendingSummaryPort {

    /** Estatística de cada categoria no ano (id da categoria → estatística). */
    Map<Integer, CategoryStatistics> statistics(int year);

    /** Mediana do gasto anual dos deputados que tiveram lançamentos no ano, em centavos. */
    OptionalLong annualSpendingMedian(int year);

    /**
     * Recalcula, numa transação, os resumos de gastos do ano: estatísticas por categoria (as informadas),
     * gasto mensal e as colunas de gasto de resumo_deputado.
     */
    void recalculateYear(int year, Collection<CategoryStatistics> statistics);
}
