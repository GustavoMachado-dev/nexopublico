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
 * core.despesa é grande (~233 mil linhas/ano) e particionada por ano. Por isso este adapter usa SQL
 * direto em vez de JPA: COPY para gravar e consultas com só as colunas necessárias para ler.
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
                .params(parameters(c.deputadoId(), c.ano(), c.mes(), c.expenseKindId()))
                .query(Long.class).single();

        List<Expense> itens = jdbc.sql("""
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
                .params(parameters(c.deputadoId(), c.ano(), c.mes(), c.expenseKindId()))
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

        return new Page<>(itens, c.pagina(), c.size(), total);
    }

    /** Lê de leitura.gasto_mensal (já agregado), não de core.despesa. */
    @Override
    public List<CategorySpending> totalsByCategory(int deputadoId, int ano, Integer mes) {
        return jdbc.sql("""
                        SELECT g.tipo_despesa_id, t.nome, sum(g.total_liquido) AS total, sum(g.lancamentos) AS lancamentos
                          FROM leitura.gasto_mensal g
                          JOIN core.tipo_despesa t ON t.id = g.tipo_despesa_id
                         WHERE g.deputado_id = :deputado AND g.ano = :ano
                           AND (CAST(:mes AS smallint) IS NULL OR g.mes = :mes)
                         GROUP BY g.tipo_despesa_id, t.nome
                         ORDER BY total DESC
                        """)
                .param("deputado", deputadoId)
                .param("ano", ano)
                .param("mes", mes)
                .query((rs, i) -> new CategorySpending(
                        rs.getInt("tipo_despesa_id"), rs.getString("nome"), rs.getLong("total"), rs.getInt("lancamentos")))
                .list();
    }

    @Override
    public List<Long> totalsByMonth(int deputadoId, int ano) {
        long[] months = new long[12];
        jdbc.sql("""
                        SELECT g.mes, sum(g.total_liquido) FROM leitura.gasto_mensal g
                         WHERE g.deputado_id = :deputado AND g.ano = :ano
                         GROUP BY g.mes
                        """)
                .param("deputado", deputadoId).param("ano", ano)
                .query(rs -> {
                    months[rs.getInt(1) - 1] = rs.getLong(2);
                });
        return Arrays.stream(months).boxed().toList();
    }

    @Override
    public Map<Integer, long[]> valuesByCategory(int ano) {
        Map<Integer, long[]> buffers = new HashMap<>();
        Map<Integer, Integer> sizes = new HashMap<>();
        jdbc.sql("SELECT tipo_despesa_id, valor_liquido FROM core.despesa WHERE ano = :ano")
                .param("ano", ano)
                .query(rs -> {
                    int tipo = rs.getInt(1);
                    long[] buffer = buffers.computeIfAbsent(tipo, k -> new long[1024]);
                    int n = sizes.getOrDefault(tipo, 0);
                    if (n == buffer.length) {
                        buffer = Arrays.copyOf(buffer, buffer.length * 2);
                        buffers.put(tipo, buffer);
                    }
                    buffer[n] = rs.getLong(2);
                    sizes.put(tipo, n + 1);
                });
        Map<Integer, long[]> resultado = new HashMap<>();
        buffers.forEach((tipo, buffer) -> resultado.put(tipo, Arrays.copyOf(buffer, sizes.get(tipo))));
        return resultado;
    }

    private static Map<String, Object> parameters(int deputado, int ano, Integer mes, Integer tipo) {
        Map<String, Object> p = new HashMap<>();
        p.put("deputado", deputado);
        p.put("ano", ano);
        p.put("mes", mes);
        p.put("tipo", tipo);
        return p;
    }

    // ------------------------------------------------------------------------------------------------
    // Gravação
    // ------------------------------------------------------------------------------------------------

    @Override
    @Transactional
    public int replaceYear(int ano, Stream<AllowanceEntry> lancamentos, int cargaId, IntConsumer beforeConfirming) {
        jdbc.sql("""
                CREATE TEMP TABLE stg_cota (
                    id_camara integer, nome text, uf text, sigla_partido text, categoria text,
                    fornecedor text, cnpj_cpf text, data_documento date, num_documento text,
                    valor_documento integer, valor_glosa integer, valor_liquido integer,
                    ano smallint, mes smallint, parcela smallint, url text
                ) ON COMMIT DROP
                """).update();

        copyToStaging(lancamentos);

        // Dimensões que ainda não existem. Deputy entra com o mínimo; os demais dados vêm da carga de deputados.
        jdbc.sql("""
                INSERT INTO core.deputado (id_camara, nome_parlamentar, carga_id)
                SELECT DISTINCT ON (id_camara) id_camara, nome, :carga FROM stg_cota ORDER BY id_camara
                ON CONFLICT (id_camara) DO NOTHING
                """).param("carga", cargaId).update();
        jdbc.sql("""
                INSERT INTO core.tipo_despesa (nome)
                SELECT DISTINCT categoria FROM stg_cota
                ON CONFLICT (nome) DO NOTHING
                """).update();
        // Arquivos antigos (2019, 2020) têm lançamentos sem nome do fornecedor: prefere uma linha com nome e,
        // se o CNPJ nunca vem com nome, usa o próprio documento.
        jdbc.sql("""
                INSERT INTO core.fornecedor (cnpj_cpf, nome)
                SELECT DISTINCT ON (cnpj_cpf) cnpj_cpf, coalesce(fornecedor, cnpj_cpf) FROM stg_cota
                 WHERE cnpj_cpf IS NOT NULL ORDER BY cnpj_cpf, fornecedor NULLS LAST
                ON CONFLICT (cnpj_cpf) DO NOTHING
                """).update();

        // A recarga de um ano troca o ano inteiro: só a partição daquele ano é afetada.
        jdbc.sql("DELETE FROM core.despesa WHERE ano = :ano").param("ano", ano).update();

        // Sigla de partido não é única no tempo: usa o partido mais recente com aquela sigla.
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
                .param("carga", cargaId)
                .param("ano", ano)
                .update();
        beforeConfirming.accept(writtenRows); // pode recusar: a exceção desfaz a troca do ano
        return writtenRows;
    }

    private void copyToStaging(Stream<AllowanceEntry> lancamentos) {
        Connection connection = DataSourceUtils.getConnection(dataSource); // a mesma da transação atual
        try {
            CopyIn copy = connection.unwrap(PGConnection.class).getCopyAPI()
                    .copyIn("COPY stg_cota FROM STDIN (FORMAT csv)");
            try {
                StringBuilder line = new StringBuilder(256);
                lancamentos.forEach(l -> {
                    line.setLength(0);
                    line.append(l.deputyChamberId()).append(',');
                    texto(line, l.nomeParlamentar()).append(',');
                    texto(line, l.uf()).append(',');
                    texto(line, l.siglaPartido()).append(',');
                    texto(line, l.categoria()).append(',');
                    texto(line, l.fornecedor()).append(',');
                    texto(line, l.cnpjCpf()).append(',');
                    if (l.dataDocumento() != null) line.append(l.dataDocumento());
                    line.append(',');
                    texto(line, l.numDocumento()).append(',');
                    line.append(l.valorDocumento()).append(',')
                         .append(l.valorGlosa()).append(',')
                         .append(l.valorLiquido()).append(',')
                         .append(l.ano()).append(',')
                         .append(l.mes()).append(',')
                         .append(l.parcela()).append(',');
                    texto(line, l.urlDocumento()).append('\n');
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

    /** Field CSV do COPY: null vira vazio sem aspas (NULL); texto vai entre aspas, com aspas duplicadas. */
    private static StringBuilder texto(StringBuilder sb, String valor) {
        if (valor == null) return sb;
        return sb.append('"').append(valor.replace("\"", "\"\"")).append('"');
    }
}
