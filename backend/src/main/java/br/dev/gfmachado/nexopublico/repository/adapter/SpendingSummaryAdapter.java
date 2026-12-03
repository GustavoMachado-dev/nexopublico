package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;
import br.dev.gfmachado.nexopublico.core.port.SpendingSummaryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.Map;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Implements the spending summary port: category statistics, yearly medians and their recalculation. */
@Component
public class SpendingSummaryAdapter implements SpendingSummaryPort {

    private final JdbcClient jdbc;

    /** Uses the JDBC client to read and rewrite the spending summaries. */
    public SpendingSummaryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Statistics of each expense category in the year, by category id. */
    @Override
    public Map<Integer, CategoryStatistics> statistics(int year) {
        return jdbc.sql("""
                    SELECT tipo_despesa_id, lancamentos, mediana, mad, p90
                      FROM leitura.estatistica_categoria WHERE ano = :ano
                """)
                .param("ano", year)
                .query(
                    (rs, i) -> new CategoryStatistics(
                        rs.getInt(1),
                        rs.getInt(2),
                        rs.getLong(3),
                        rs.getLong(4),
                        rs.getLong(5)
                    )
                )
                .stream()
        .collect(Collectors.toMap(CategoryStatistics::expenseKindId, Function.identity()));
    }

    /** Median of the deputies' net spending in the year, among those with entries; empty without any. */
    @Override
    public OptionalLong annualSpendingMedian(int year) {
        Double median = jdbc.sql("""
                    SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY gasto_liquido)
                      FROM leitura.resumo_deputado WHERE ano = :ano AND lancamentos > 0
                """)
                .param("ano", year)
                .query((rs, i) -> rs.getObject(1) == null ? null : rs.getDouble(1))
                .list()
        .getFirst();

        return median == null ? OptionalLong.empty() : OptionalLong.of(Math.round(median));
    }

    /**
     * Rewrites the year's category statistics, monthly spending and deputy summaries, in one
     * transaction.
     *
     * @throws IllegalStateException when the year's legislative term is not loaded
     */
    @Override
    @Transactional
    public void recalculateYear(int year, Collection<CategoryStatistics> statistics) {
        Integer term = jdbc.sql("""
                    SELECT id FROM core.legislatura
                     WHERE make_date(:ano, 7, 1) BETWEEN data_inicio AND data_fim
                """)
                .param("ano", year)
                .query(Integer.class)
                .optional()
        .orElseThrow(
            () -> new IllegalStateException(
                "Legislatura de " + year + " não cadastrada: rode a carga de cadastros básicos antes"
            )
        );

        jdbc.sql("DELETE FROM leitura.estatistica_categoria WHERE ano = :ano")
                .param("ano", year)
        .update();

        for (CategoryStatistics e : statistics) {
            jdbc.sql("""
                        INSERT INTO leitura.estatistica_categoria (ano, tipo_despesa_id, lancamentos, mediana, mad, p90)
                        VALUES (:ano, :tipo, :lancamentos, :mediana, :mad, :p90)
                    """)
                    .param("ano", year)
                    .param("tipo", e.expenseKindId())
                    .param("lancamentos", e.entries())
                    .param("mediana", e.median())
                    .param("mad", e.mad())
                    .param("p90", e.p90())
            .update();
        }

        // Party and state of the month: the most frequent (the deputy may have switched parties during
        // the month).
        jdbc.sql("DELETE FROM leitura.gasto_mensal WHERE ano = :ano")
                .param("ano", year)
        .update();

        jdbc.sql("""
                    INSERT INTO leitura.gasto_mensal (ano, mes, deputado_id, tipo_despesa_id, partido_id, uf,
                                                      total_liquido, lancamentos)
                    SELECT ano, mes, deputado_id, tipo_despesa_id,
                           mode() WITHIN GROUP (ORDER BY partido_id),
                           mode() WITHIN GROUP (ORDER BY uf),
                           sum(valor_liquido), count(*)
                      FROM core.despesa WHERE ano = :ano
                     GROUP BY ano, mes, deputado_id, tipo_despesa_id
                """)
                .param("ano", year)
        .update();

        // Clears the year and rewrites it: a deputy who no longer has entries also ends up correct.
        jdbc.sql("""
                    UPDATE leitura.resumo_deputado SET gasto_liquido = 0, lancamentos = 0, calculado_em = now()
                     WHERE ano = :ano
                """)
                .param("ano", year)
        .update();

        jdbc.sql("""
                    INSERT INTO leitura.resumo_deputado (deputado_id, ano, legislatura_id, gasto_liquido, lancamentos)
                    SELECT deputado_id, ano, :legislatura, sum(valor_liquido), count(*)
                      FROM core.despesa WHERE ano = :ano
                     GROUP BY deputado_id, ano
                    ON CONFLICT (deputado_id, ano) DO UPDATE
                       SET gasto_liquido = EXCLUDED.gasto_liquido,
                           lancamentos   = EXCLUDED.lancamentos,
                           calculado_em  = now()
                """)
                .param("ano", year)
                .param("legislatura", term)
        .update();
    }
}
