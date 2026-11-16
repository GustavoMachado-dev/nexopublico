package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportPort;
import org.postgresql.PGConnection;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceUtils;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Downloadable datasets: each one's query ({@code resources/exportacao/{codigo}.sql}) is written as CSV by
 * PostgreSQL's COPY ... TO STDOUT, without passing the rows through the JVM one by one. The dictionary sits next to
 * it ({@code {codigo}.json}). The year goes into the SQL as an integer (COPY does not accept parameters).
 */
@Component
public class DatasetExportAdapter implements DatasetExportPort {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JdbcClient jdbc;
    private final DataSource dataSource;
    private final Map<ExportDataset, String> queries = new ConcurrentHashMap<>();
    private final Map<ExportDataset, Dictionary> dictionaries = new ConcurrentHashMap<>();

    public DatasetExportAdapter(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    @Override
    public List<Integer> years(ExportDataset dataset) {
        if (dataset == ExportDataset.METRICAS_DEPUTADOS) {
            return jdbc.sql("SELECT DISTINCT ano FROM leitura.resumo_deputado ORDER BY 1").query(Integer.class).list();
        }
        // Years with a completed data load of the dataset's main file.
        return jdbc.sql("""
                        SELECT DISTINCT extract(year FROM referencia_inicio)::int FROM controle.carga
                         WHERE status = 'CONCLUIDA' AND recurso = :recurso AND referencia_inicio IS NOT NULL ORDER BY 1
                        """)
                .param("recurso", dataset.resources().getFirst()).query(Integer.class).list();
    }

    @Override
    @Transactional(readOnly = true, timeout = 600)
    public long write(ExportDataset dataset, int year, OutputStream output) {
        String sql = queries.computeIfAbsent(dataset, this::readQuery).replace("{ano}", Integer.toString(year));
        try {
            // The current transaction's connection (DataSourceUtils), so the timeout and read-only mode apply.
            return DataSourceUtils.getConnection(dataSource).unwrap(PGConnection.class).getCopyAPI()
                    .copyOut("COPY (" + sql + ") TO STDOUT WITH (FORMAT csv, HEADER, ENCODING 'UTF8')", output);
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao exportar " + dataset.code() + " de " + year, e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<Integer> loads(ExportDataset dataset, int year) {
        return jdbc.sql("""
                        SELECT DISTINCT ON (recurso) id FROM controle.carga
                         WHERE status = 'CONCLUIDA' AND recurso = ANY(:recursos)
                           AND (referencia_inicio IS NULL OR extract(year FROM referencia_inicio) = :ano)
                         ORDER BY recurso, id DESC
                        """)
                .param("recursos", dataset.resources().toArray(String[]::new)).param("ano", year)
                .query(Integer.class).list().stream().sorted().toList();
    }

    @Override
    public List<ReferenceQueries.LatestDataLoad> origins(List<Integer> loads) {
        if (loads.isEmpty()) return List.of();
        return jdbc.sql("""
                        SELECT recurso, extract(year FROM referencia_inicio)::int, concluida_em, linhas_gravadas, id, origem,
                               encode(hash_conteudo, 'hex')
                          FROM controle.carga WHERE id = ANY(:ids) ORDER BY recurso, referencia_inicio
                        """)
                .param("ids", loads.toArray(Integer[]::new))
                .query((rs, i) -> new ReferenceQueries.LatestDataLoad(rs.getString(1), (Integer) rs.getObject(2),
                        rs.getObject(3, OffsetDateTime.class), (Integer) rs.getObject(4), rs.getInt(5), rs.getString(6),
                        rs.getString(7)))
                .list();
    }

    @Override
    public Dictionary dictionary(ExportDataset dataset) {
        return dictionaries.computeIfAbsent(dataset, c -> {
            try (InputStream in = resource(c, ".json")) {
                return JSON.readValue(in, Dictionary.class);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** The SQL without its comment lines. */
    private String readQuery(ExportDataset dataset) {
        try (InputStream in = resource(dataset, ".sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(l -> !l.stripLeading().startsWith("--"))
                    .collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static InputStream resource(ExportDataset dataset, String extension) throws IOException {
        return new ClassPathResource("exportacao/" + dataset.code() + extension).getInputStream();
    }
}
