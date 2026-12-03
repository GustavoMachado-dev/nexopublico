package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import org.postgresql.PGConnection;
import org.postgresql.copy.CopyIn;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

/**
 * {@code core.despesa} is large (~233 thousand rows/year) and partitioned by year. That is why this adapter uses
 * plain SQL instead of JPA: COPY to write, and queries with only the needed columns to read.
 */
@Component
public class ExpenseAdapter implements ExpensePort {

    private final JdbcClient jdbc;
    private final DataSource dataSource;

    public ExpenseAdapter(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    // ------------------------------------------------------------------------------------------------
    // Leitura
    // ------------------------------------------------------------------------------------------------

    private static final String FILTER = """
            WHERE d.deputado_id = :deputado AND d.ano = :ano
              AND (CAST(:mes AS smallint) IS NULL OR d.mes = :mes)
              AND (CAST(:tipo AS smallint) IS NULL OR d.tipo_despesa_id = :tipo)
            """;

    @Override
    public Page<Expense> list(ExpenseCriteria c) {
        long total = jdbc.sql("SELECT count(*) FROM core.despesa d " + FILTER)
                .params(parameters(c.deputyId(), c.year(), c.month(), c.expenseKindId()))
                .query(Long.class).single();

        List<Expense> items = jdbc.sql("""
                        SELECT d.id, d.ano, d.mes, d.data_documento, d.tipo_despesa_id, t.nome AS categoria,
                               f.nome AS fornecedor, f.cnpj_cpf, d.num_documento,
                               d.valor_documento, d.valor_glosa, d.valor_liquido, d.url_documento
                          FROM core.despesa d
                          JOIN core.tipo_despesa t ON t.id = d.tipo_despesa_id
                          LEFT JOIN core.fornecedor f ON f.id = d.fornecedor_id
                        """ + FILTER + """
                         ORDER BY d.mes DESC, d.data_documento DESC NULLS LAST, d.id DESC
                         LIMIT :limite OFFSET :deslocamento
                        """)
                .params(parameters(c.deputyId(), c.year(), c.month(), c.expenseKindId()))
                .param("limite", c.size())
                .param("deslocamento", c.offset())
                .query((rs, i) -> new Expense(
                        rs.getLong("id"),
                        rs.getInt("ano"),
                        rs.getInt("mes"),
                        rs.getObject("data_documento", java.time.LocalDate.class),
                        rs.getInt("tipo_despesa_id"),
                        rs.getString("categoria"),
                        rs.getString("fornecedor"),
                        rs.getString("cnpj_cpf"),
                        rs.getString("num_documento"),
                        rs.getLong("valor_documento"),
                        rs.getLong("valor_glosa"),
                        rs.getLong("valor_liquido"),
                        rs.getString("url_documento")))
                .list();

        return new Page<>(items, c.page(), c.size(), total);
    }

    /** Reads from {@code leitura.gasto_mensal} (already aggregated), not from {@code core.despesa}. */
    @Override
    public List<CategorySpending> totalsByCategory(int deputyId, int year, Integer month) {
        return jdbc.sql("""
                        SELECT g.tipo_despesa_id, t.nome, sum(g.total_liquido) AS total, sum(g.lancamentos) AS lancamentos
                          FROM leitura.gasto_mensal g
                          JOIN core.tipo_despesa t ON t.id = g.tipo_despesa_id
                         WHERE g.deputado_id = :deputado AND g.ano = :ano
                           AND (CAST(:mes AS smallint) IS NULL OR g.mes = :mes)
                         GROUP BY g.tipo_despesa_id, t.nome
                         ORDER BY total DESC
                        """)
                .param("deputado", deputyId)
                .param("ano", year)
                .param("mes", month)
                .query((rs, i) -> new CategorySpending(
                        rs.getInt("tipo_despesa_id"), rs.getString("nome"), rs.getLong("total"), rs.getInt("lancamentos")))
                .list();
    }

    @Override
    public List<Long> totalsByMonth(int deputyId, int year) {
        long[] months = new long[12];
        jdbc.sql("""
                        SELECT g.mes, sum(g.total_liquido) FROM leitura.gasto_mensal g
                         WHERE g.deputado_id = :deputado AND g.ano = :ano
                         GROUP BY g.mes
                        """)
                .param("deputado", deputyId).param("ano", year)
                .query(rs -> {
                    months[rs.getInt(1) - 1] = rs.getLong(2);
                });
        return Arrays.stream(months).boxed().toList();
    }

    @Override
    public Map<Integer, long[]> valuesByCategory(int year) {
        Map<Integer, long[]> buffers = new HashMap<>();
        Map<Integer, Integer> sizes = new HashMap<>();
        jdbc.sql("SELECT tipo_despesa_id, valor_liquido FROM core.despesa WHERE ano = :ano")
                .param("ano", year)
                .query(rs -> {
                    int kind = rs.getInt(1);
                    long[] buffer = buffers.computeIfAbsent(kind, k -> new long[1024]);
                    int n = sizes.getOrDefault(kind, 0);
                    if (n == buffer.length) {
                        buffer = Arrays.copyOf(buffer, buffer.length * 2);
                        buffers.put(kind, buffer);
                    }
                    buffer[n] = rs.getLong(2);
                    sizes.put(kind, n + 1);
                });
        Map<Integer, long[]> result = new HashMap<>();
        buffers.forEach((kind, buffer) -> result.put(kind, Arrays.copyOf(buffer, sizes.get(kind))));
        return result;
    }

    private static Map<String, Object> parameters(int deputy, int year, Integer month, Integer kind) {
        Map<String, Object> p = new HashMap<>();
        p.put("deputado", deputy);
        p.put("ano", year);
        p.put("mes", month);
        p.put("tipo", kind);
        return p;
    }

    // ------------------------------------------------------------------------------------------------
    // Writing
    // ------------------------------------------------------------------------------------------------

    @Override
    @Transactional
    public int replaceYear(int year, Stream<AllowanceEntry> entries, int loadId, IntConsumer beforeConfirming) {
        jdbc.sql("""
                CREATE TEMP TABLE stg_cota (
                    id_camara integer, nome text, uf text, sigla_partido text, categoria text,
                    fornecedor text, cnpj_cpf text, data_documento date, num_documento text,
                    valor_documento integer, valor_glosa integer, valor_liquido integer,
                    ano smallint, mes smallint, parcela smallint, url text
                ) ON COMMIT DROP
                """).update();

        copyToStaging(entries);

        // Dimensions that do not exist yet. A deputy goes in with the minimum; the rest comes from the deputies load.
        jdbc.sql("""
                INSERT INTO core.deputado (id_camara, nome_parlamentar, carga_id)
                SELECT DISTINCT ON (id_camara) id_camara, nome, :carga FROM stg_cota ORDER BY id_camara
                ON CONFLICT (id_camara) DO NOTHING
                """).param("carga", loadId).update();
        jdbc.sql("""
                INSERT INTO core.tipo_despesa (nome)
                SELECT DISTINCT categoria FROM stg_cota
                ON CONFLICT (nome) DO NOTHING
                """).update();
        // Old files (2019, 2020) have entries without the supplier name: prefer a row with a name and,
        // if the CNPJ never comes with a name, use the document itself.
        jdbc.sql("""
                INSERT INTO core.fornecedor (cnpj_cpf, nome)
                SELECT DISTINCT ON (cnpj_cpf) cnpj_cpf, coalesce(fornecedor, cnpj_cpf) FROM stg_cota
                 WHERE cnpj_cpf IS NOT NULL ORDER BY cnpj_cpf, fornecedor NULLS LAST
                ON CONFLICT (cnpj_cpf) DO NOTHING
                """).update();

        // Reloading a year replaces the whole year: only that year's partition is affected.
        jdbc.sql("DELETE FROM core.despesa WHERE ano = :ano").param("ano", year).update();

        // A party acronym is not unique over time: use the most recent party with that acronym.
        int writtenRows = jdbc.sql("""
                WITH partido_por_sigla AS (
                    SELECT DISTINCT ON (sigla) sigla, id FROM core.partido ORDER BY sigla, id_camara DESC
                )
                INSERT INTO core.despesa (ano, mes, deputado_id, partido_id, uf, tipo_despesa_id, fornecedor_id,
                                          data_documento, num_documento, valor_documento, valor_glosa,
                                          valor_liquido, parcela, url_documento, carga_id)
                SELECT s.ano, s.mes, d.id, p.id, u.sigla, t.id, f.id,
                       s.data_documento, s.num_documento, s.valor_documento, s.valor_glosa,
                       s.valor_liquido, s.parcela, s.url, :carga
                  FROM stg_cota s
                  JOIN core.deputado d ON d.id_camara = s.id_camara
                  JOIN core.tipo_despesa t ON t.nome = s.categoria
                  LEFT JOIN core.fornecedor f ON f.cnpj_cpf = s.cnpj_cpf
                  LEFT JOIN partido_por_sigla p ON p.sigla = s.sigla_partido
                  LEFT JOIN core.uf u ON u.sigla = s.uf
                 WHERE s.ano = :ano
                """)
                .param("carga", loadId)
                .param("ano", year)
                .update();
        // may reject: the exception rolls back the year replacement
        beforeConfirming.accept(writtenRows);
        return writtenRows;
    }

    private void copyToStaging(Stream<AllowanceEntry> entries) {
        // the current transaction's connection
        Connection connection = DataSourceUtils.getConnection(dataSource);
        try {
            CopyIn copy = connection.unwrap(PGConnection.class).getCopyAPI()
                    .copyIn("COPY stg_cota FROM STDIN (FORMAT csv)");
            try {
                StringBuilder line = new StringBuilder(256);
                entries.forEach(l -> {
                    line.setLength(0);
                    line.append(l.deputyChamberId()).append(',');
                    text(line, l.parliamentaryName()).append(',');
                    text(line, l.stateCode()).append(',');
                    text(line, l.partyAcronym()).append(',');
                    text(line, l.category()).append(',');
                    text(line, l.supplier()).append(',');
                    text(line, l.cnpjCpf()).append(',');
                    if (l.documentDate() != null) line.append(l.documentDate());
                    line.append(',');
                    text(line, l.documentNumber()).append(',');
                    line.append(l.documentAmount()).append(',')
                         .append(l.disallowedAmount()).append(',')
                         .append(l.netAmount()).append(',')
                         .append(l.year()).append(',')
                         .append(l.month()).append(',')
                         .append(l.installment()).append(',');
                    text(line, l.documentUrl()).append('\n');
                    byte[] bytes = line.toString().getBytes(StandardCharsets.UTF_8);
                    try {
                        copy.writeToCopy(bytes, 0, bytes.length);
                    } catch (SQLException e) {
                        throw new IllegalStateException("Falha no COPY da cota", e);
                    }
                });
                copy.endCopy();
            } finally {
                if (copy.isActive()) copy.cancelCopy();
            }
        } catch (SQLException e) {
            throw new IllegalStateException("Falha no COPY da cota", e);
        }
    }

    /** COPY CSV field: null becomes empty without quotes (NULL); text goes in quotes, with doubled quotes. */
    private static StringBuilder text(StringBuilder sb, String value) {
        if (value == null) return sb;
        return sb.append('"').append(value.replace("\"", "\"\"")).append('"');
    }
}
