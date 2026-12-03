package br.dev.gfmachado.nexopublico.repository.adapter.query;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.query.DeputyQueryAdapter.emptyToNull;

/**
 * Implements {@link br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort} over the expenses and the
 * {@code leitura} summaries.
 */
@Component
public class SpendingQueryAdapter implements SpendingQueryPort {

    private static final String MONTHLY_FILTER = """
             WHERE g.ano = :ano
               AND (CAST(:mes AS smallint) IS NULL OR g.mes = :mes)
               AND (CAST(:partido AS text) IS NULL
                    OR g.partido_id IN (SELECT id FROM core.partido WHERE upper(sigla) = upper(:partido)))
               AND (CAST(:uf AS text) IS NULL OR g.uf = upper(:uf))
               AND (CAST(:categoria AS smallint) IS NULL OR g.tipo_despesa_id = :categoria)
            """;

    private final JdbcClient jdbc;

    public SpendingQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public SpendingQueries.Overview overview(SpendingQueries.Filter f, int rankingLimit) {
        Map<String, Object> p = new HashMap<>();

        p.put("ano", f.year());
        p.put("mes", f.month());
        p.put("partido", emptyToNull(f.party()));
        p.put("uf", emptyToNull(f.stateCode()));
        p.put("categoria", f.category());

        long[] totals = jdbc.sql("""
                        SELECT COALESCE(sum(total_liquido), 0), COALESCE(sum(lancamentos), 0), count(DISTINCT deputado_id)
                          FROM leitura.gasto_mensal g
                        """ + MONTHLY_FILTER)
                        .params(p)
                        .query(
                                (rs, i) -> new long[]{
                                        rs.getLong(1),
                                        rs.getLong(2),
                                        rs.getLong(3)
                                }
                        )
        .single();

        List<SpendingQueries.MonthValue> series = jdbc.sql("""
                        SELECT g.mes, sum(g.total_liquido) FROM leitura.gasto_mensal g
                        """ + MONTHLY_FILTER + " GROUP BY g.mes ORDER BY g.mes")
                        .params(p)
                        .query(
                                (rs, i) -> new SpendingQueries.MonthValue(
                                        rs.getInt(1),
                                        rs.getLong(2)
                                )
                        )
        .list();

        List<CategorySpending> categories = jdbc.sql("""
                        SELECT g.tipo_despesa_id, t.nome, sum(g.total_liquido) AS total, sum(g.lancamentos)
                          FROM leitura.gasto_mensal g JOIN core.tipo_despesa t ON t.id = g.tipo_despesa_id
                        """ + MONTHLY_FILTER + " GROUP BY g.tipo_despesa_id, t.nome ORDER BY total DESC")
                        .params(p)
                        .query(
                                (rs, i) -> new CategorySpending(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getLong(3),
                                        rs.getInt(4)
                                )
                        )
        .list();

        // All deputies (distribution on the page); the ranking is the first ones.
        List<SpendingQueries.DeputySpending> deputies = jdbc.sql("""
                        SELECT d.id_camara, d.nome_parlamentar,
                               (array_agg(pt.sigla ORDER BY g.mes DESC) FILTER (WHERE pt.sigla IS NOT NULL))[1],
                               (array_agg(g.uf ORDER BY g.mes DESC) FILTER (WHERE g.uf IS NOT NULL))[1],
                               sum(g.total_liquido) AS total, sum(g.lancamentos)
                          FROM leitura.gasto_mensal g
                          JOIN core.deputado d ON d.id = g.deputado_id
                          LEFT JOIN core.partido pt ON pt.id = g.partido_id
                        """ + MONTHLY_FILTER + """
                         GROUP BY d.id_camara, d.nome_parlamentar
                         ORDER BY total DESC, d.nome_parlamentar
                        """)
                        .params(p)
                        .query(
                                (rs, i) -> new SpendingQueries.DeputySpending(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getLong(5),
                                        rs.getInt(6)
                                )
                        )
        .list();

        List<SpendingQueries.PartySpending> parties = jdbc.sql("""
                        SELECT COALESCE(pt.sigla, 'Sem partido'), sum(g.total_liquido) AS total, count(DISTINCT g.deputado_id)
                          FROM leitura.gasto_mensal g LEFT JOIN core.partido pt ON pt.id = g.partido_id
                        """ + MONTHLY_FILTER + " GROUP BY 1 ORDER BY total DESC")
                        .params(p)
                        .query(
                                (rs, i) -> new SpendingQueries.PartySpending(
                                        rs.getString(1),
                                        rs.getLong(2),
                                        rs.getInt(3)
                                )
                        )
        .list();

        List<SpendingQueries.StateSpending> states = jdbc.sql("""
                        SELECT g.uf, sum(g.total_liquido) AS total, count(DISTINCT g.deputado_id)
                          FROM leitura.gasto_mensal g
                        """ + MONTHLY_FILTER + " AND g.uf IS NOT NULL GROUP BY g.uf ORDER BY g.uf")
                        .params(p)
                        .query(
                                (rs, i) -> new SpendingQueries.StateSpending(
                                        rs.getString(1),
                                        rs.getLong(2),
                                        rs.getInt(3)
                                )
                        )
        .list();

        return new SpendingQueries.Overview(
                totals[0],
                totals[1],
                (int) totals[2],
                series,
                categories,
                deputies.subList(0, Math.min(rankingLimit, deputies.size())),
                parties,
                deputies,
                states
        );
    }

    @Override
    public Page<SpendingQueries.Supplier> suppliers(SpendingQueries.SupplierFilter f) {
        Map<String, Object> p = new HashMap<>();

        p.put("ano", f.year());
        p.put("busca", emptyToNull(f.search()));
        p.put("digitos", f.search() == null ? null : emptyToNull(f.search().replaceAll("\\D", "")));
        p.put("categoria", f.category());

        String aggregate = """
                SELECT d.fornecedor_id, sum(d.valor_liquido) AS total, count(*) AS lancamentos,
                       count(DISTINCT d.deputado_id) AS deputados
                  FROM core.despesa d
                  JOIN core.fornecedor fo ON fo.id = d.fornecedor_id
                 WHERE d.ano = :ano
                   AND (CAST(:categoria AS smallint) IS NULL OR d.tipo_despesa_id = :categoria)
                   AND (CAST(:busca AS text) IS NULL
                        OR core.normalizar(fo.nome) LIKE '%' || core.normalizar(:busca) || '%'
                        OR (CAST(:digitos AS text) IS NOT NULL AND length(:digitos) >= 5 AND fo.cnpj_cpf LIKE :digitos || '%'))
                 GROUP BY d.fornecedor_id
                """;

        long total = jdbc.sql("SELECT count(*) FROM (" + aggregate + ") x")
                        .params(p)
                        .query(Long.class)
        .single();

        p.put("limite", f.size());
        p.put("deslocamento", f.offset());

        List<SpendingQueries.Supplier> items = jdbc.sql("SELECT fo.id, fo.nome, fo.cnpj_cpf, a.total, a.lancamentos, "
                        + "a.deputados FROM (" + aggregate + ") a JOIN core.fornecedor fo ON fo.id = a.fornecedor_id "
                        + "ORDER BY a.total DESC, fo.id LIMIT :limite OFFSET :deslocamento")
                        .params(p)
                        .query(
                                (rs, i) -> new SpendingQueries.Supplier(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getLong(4),
                                        rs.getInt(5),
                                        rs.getInt(6)
                                )
                        )
        .list();

        return new Page<>(items, f.page(), f.size(), total);
    }

    @Override
    public Page<SpendingQueries.UnusualEntry> unusualEntries(SpendingQueries.UnusualEntriesFilter f) {
        List<Integer> categories = f.limits().keySet().stream()
                        .filter(c -> f.category() == null || c.equals(f.category()))
                        .sorted()
        .toList();

        if (categories.isEmpty()) return new Page<>(List.of(), f.page(), f.size(), 0);

        Map<String, Object> p = new HashMap<>();

        p.put("ano", f.year());

        p.put(
                "cats",
                pgArray(
                        categories.stream()
                                .map(String::valueOf)
                        .toList()
                )
        );

        p.put(
                "lims",
                pgArray(
                        categories.stream()
                                .map(c -> String.valueOf(f.limits().get(c)[0]))
                        .toList()
                )
        );

        p.put(
                "meds",
                pgArray(
                        categories.stream()
                                .map(c -> String.valueOf(f.limits().get(c)[1]))
                        .toList()
                )
        );

        // Each category's limit and median go in as arrays:
        // the entry is compared with those of its own category.
        String above = """
                  JOIN unnest(CAST(:cats AS smallint[]), CAST(:lims AS bigint[]), CAST(:meds AS bigint[]))
                       AS l(tipo, limite, mediana) ON l.tipo = d.tipo_despesa_id AND d.valor_liquido > l.limite
                """;

        long total = jdbc.sql("SELECT count(*) FROM core.despesa d" + above + " WHERE d.ano = :ano")
                        .params(p)
                        .query(Long.class)
        .single();

        String order = switch (f.order() == null ? "" : f.order()) {
            case "valor" -> "d.valor_liquido DESC";
            case "data" -> "d.data_documento DESC NULLS LAST";
            default -> "d.valor_liquido::numeric / l.limite DESC";
        };

        p.put("limite", f.size());
        p.put("deslocamento", f.offset());

        List<SpendingQueries.UnusualEntry> items = jdbc.sql("""
                        SELECT dp.id_camara, dp.nome_parlamentar, pt.sigla, d.uf, t.id, t.nome, fo.id, fo.nome,
                               fo.cnpj_cpf, d.data_documento, d.num_documento, d.valor_liquido, l.limite, l.mediana,
                               d.url_documento
                          FROM core.despesa d
                        """ + above + """
                          JOIN core.deputado dp        ON dp.id = d.deputado_id
                          JOIN core.tipo_despesa t     ON t.id = d.tipo_despesa_id
                          LEFT JOIN core.partido pt    ON pt.id = d.partido_id
                          LEFT JOIN core.fornecedor fo ON fo.id = d.fornecedor_id
                         WHERE d.ano = :ano
                        """ + " ORDER BY " + order + ", d.id LIMIT :limite OFFSET :deslocamento")
                        .params(p)
                        .query(
                                (rs, i) -> new SpendingQueries.UnusualEntry(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getInt(5),
                                        rs.getString(6),
                                        (Integer) rs.getObject(7, Integer.class),
                                        rs.getString(8),
                                        rs.getString(9),
                                        rs.getObject(10, LocalDate.class),
                                        rs.getString(11),
                                        rs.getLong(12),
                                        rs.getLong(13),
                                        rs.getLong(14),
                                        rs.getString(15)
                                )
                        )
        .list();

        return new Page<>(items, f.page(), f.size(), total);
    }

    @Override
    public Map<Integer, String> categories() {
        Map<Integer, String> names = new HashMap<>();

        jdbc.sql("SELECT id, nome FROM core.tipo_despesa")
        .query(rs -> { names.put(rs.getInt(1), rs.getString(2)); });

        return names;
    }

    /** Postgres array literal from numbers already converted to text (nothing comes from the user). */
    private static String pgArray(List<String> numbers) {
        return "{" + String.join(",", numbers) + "}";
    }

    @Override
    public Optional<SpendingQueries.SupplierDetail> supplier(int id, int year) {
        Optional<String[]> data = jdbc.sql("SELECT nome, cnpj_cpf FROM core.fornecedor WHERE id = :id")
                        .param("id", id)
                        .query(
                                (rs, i) -> new String[]{
                                        rs.getString(1),
                                        rs.getString(2)
                                }
                        )
        .optional();

        if (data.isEmpty()) return Optional.empty();

        long[] totals = jdbc.sql("""
                        SELECT COALESCE(sum(valor_liquido), 0), count(*) FROM core.despesa
                         WHERE ano = :ano AND fornecedor_id = :id
                        """)
                        .param("ano", year)
                        .param("id", id)
                        .query(
                                (rs, i) -> new long[]{
                                        rs.getLong(1),
                                        rs.getLong(2)
                                }
                        )
        .single();

        List<SpendingQueries.DeputySpending> byDeputy = jdbc.sql("""
                        SELECT dp.id_camara, dp.nome_parlamentar,
                               (array_agg(pt.sigla ORDER BY d.mes DESC) FILTER (WHERE pt.sigla IS NOT NULL))[1],
                               (array_agg(d.uf ORDER BY d.mes DESC) FILTER (WHERE d.uf IS NOT NULL))[1],
                               sum(d.valor_liquido) AS total, count(*)
                          FROM core.despesa d
                          JOIN core.deputado dp ON dp.id = d.deputado_id
                          LEFT JOIN core.partido pt ON pt.id = d.partido_id
                         WHERE d.ano = :ano AND d.fornecedor_id = :id
                         GROUP BY dp.id_camara, dp.nome_parlamentar ORDER BY total DESC LIMIT 100
                        """)
                        .param("ano", year)
                        .param("id", id)
                        .query(
                                (rs, i) -> new SpendingQueries.DeputySpending(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getLong(5),
                                        rs.getInt(6)
                                )
                        )
        .list();

        List<SpendingQueries.MonthValue> series = jdbc.sql("""
                        SELECT mes, sum(valor_liquido) FROM core.despesa WHERE ano = :ano AND fornecedor_id = :id
                         GROUP BY mes ORDER BY mes
                        """)
                        .param("ano", year)
                        .param("id", id)
                        .query(
                                (rs, i) -> new SpendingQueries.MonthValue(
                                        rs.getInt(1),
                                        rs.getLong(2)
                                )
                        )
        .list();

        List<CategorySpending> categories = jdbc.sql("""
                        SELECT d.tipo_despesa_id, t.nome, sum(d.valor_liquido) AS total, count(*)
                          FROM core.despesa d JOIN core.tipo_despesa t ON t.id = d.tipo_despesa_id
                         WHERE d.ano = :ano AND d.fornecedor_id = :id
                         GROUP BY d.tipo_despesa_id, t.nome ORDER BY total DESC
                        """)
                        .param("ano", year)
                        .param("id", id)
                        .query(
                                (rs, i) -> new CategorySpending(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getLong(3),
                                        rs.getInt(4)
                                )
                        )
        .list();

        return Optional.of(
                new SpendingQueries.SupplierDetail(
                        id,
                        data.get()[0],
                        data.get()[1],
                        year,
                        totals[0],
                        (int) totals[1],
                        byDeputy,
                        series,
                        categories
                )
        );
    }
}
