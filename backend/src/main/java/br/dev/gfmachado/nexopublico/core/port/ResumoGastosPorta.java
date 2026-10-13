package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.EstatisticaCategoria;

import java.util.Collection;
import java.util.Map;
import java.util.OptionalLong;

/** Tabelas do esquema leitura ligadas a gastos. */
public interface ResumoGastosPorta {

    /** Estatística de cada categoria no ano (id da categoria → estatística). */
    Map<Integer, EstatisticaCategoria> estatisticas(int ano);

    /** Mediana do gasto anual dos deputados que tiveram lançamentos no ano, em centavos. */
    OptionalLong medianaGastoAnual(int ano);

    /**
     * Recalcula, numa transação, os resumos de gastos do ano: estatísticas por categoria (as informadas),
     * gasto mensal e as colunas de gasto de resumo_deputado.
     */
    void recalcularAno(int ano, Collection<EstatisticaCategoria> estatisticas);
}
