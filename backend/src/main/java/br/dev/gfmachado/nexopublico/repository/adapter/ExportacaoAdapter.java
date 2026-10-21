package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoPorta;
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
 * Conjuntos da base para download: a consulta de cada um (resources/exportacao/{codigo}.sql) é escrita em CSV
 * pelo COPY ... TO STDOUT do PostgreSQL, sem passar as linhas pela JVM uma a uma. O dicionário fica ao lado
 * ({codigo}.json). O ano entra no SQL como inteiro (o COPY não aceita parâmetros).
 */
@Component
public class ExportacaoAdapter implements ExportacaoPorta {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final JdbcClient jdbc;
    private final DataSource dataSource;
    private final Map<ConjuntoExportacao, String> consultas = new ConcurrentHashMap<>();
    private final Map<ConjuntoExportacao, Dicionario> dicionarios = new ConcurrentHashMap<>();

    public ExportacaoAdapter(JdbcClient jdbc, DataSource dataSource) {
        this.jdbc = jdbc;
        this.dataSource = dataSource;
    }

    @Override
    public List<Integer> anos(ConjuntoExportacao conjunto) {
        if (conjunto == ConjuntoExportacao.METRICAS_DEPUTADOS) {
            return jdbc.sql("SELECT DISTINCT ano FROM leitura.resumo_deputado ORDER BY 1").query(Integer.class).list();
        }
        // Anos com carga concluída do arquivo principal do conjunto.
        return jdbc.sql("""
                        SELECT DISTINCT extract(year FROM referencia_inicio)::int FROM controle.carga
                         WHERE status = 'CONCLUIDA' AND recurso = :recurso AND referencia_inicio IS NOT NULL ORDER BY 1
                        """)
                .param("recurso", conjunto.recursos().getFirst()).query(Integer.class).list();
    }

    @Override
    @Transactional(readOnly = true, timeout = 600)
    public long escrever(ConjuntoExportacao conjunto, int ano, OutputStream saida) {
        String sql = consultas.computeIfAbsent(conjunto, this::lerConsulta).replace("{ano}", Integer.toString(ano));
        try {
            // A conexão da transação atual (DataSourceUtils), para valer o timeout e o modo somente leitura.
            return DataSourceUtils.getConnection(dataSource).unwrap(PGConnection.class).getCopyAPI()
                    .copyOut("COPY (" + sql + ") TO STDOUT WITH (FORMAT csv, HEADER, ENCODING 'UTF8')", saida);
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao exportar " + conjunto.codigo() + " de " + ano, e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public List<Integer> cargas(ConjuntoExportacao conjunto, int ano) {
        return jdbc.sql("""
                        SELECT DISTINCT ON (recurso) id FROM controle.carga
                         WHERE status = 'CONCLUIDA' AND recurso = ANY(:recursos)
                           AND (referencia_inicio IS NULL OR extract(year FROM referencia_inicio) = :ano)
                         ORDER BY recurso, id DESC
                        """)
                .param("recursos", conjunto.recursos().toArray(String[]::new)).param("ano", ano)
                .query(Integer.class).list().stream().sorted().toList();
    }

    @Override
    public List<ReferenciasConsulta.UltimaCarga> origens(List<Integer> cargas) {
        if (cargas.isEmpty()) return List.of();
        return jdbc.sql("""
                        SELECT recurso, extract(year FROM referencia_inicio)::int, concluida_em, linhas_gravadas, id, origem,
                               encode(hash_conteudo, 'hex')
                          FROM controle.carga WHERE id = ANY(:ids) ORDER BY recurso, referencia_inicio
                        """)
                .param("ids", cargas.toArray(Integer[]::new))
                .query((rs, i) -> new ReferenciasConsulta.UltimaCarga(rs.getString(1), (Integer) rs.getObject(2),
                        rs.getObject(3, OffsetDateTime.class), (Integer) rs.getObject(4), rs.getInt(5), rs.getString(6),
                        rs.getString(7)))
                .list();
    }

    @Override
    public Dicionario dicionario(ConjuntoExportacao conjunto) {
        return dicionarios.computeIfAbsent(conjunto, c -> {
            try (InputStream in = recurso(c, ".json")) {
                return JSON.readValue(in, Dicionario.class);
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        });
    }

    /** O SQL sem as linhas de comentário. */
    private String lerConsulta(ConjuntoExportacao conjunto) {
        try (InputStream in = recurso(conjunto, ".sql")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).lines()
                    .filter(l -> !l.stripLeading().startsWith("--"))
                    .collect(Collectors.joining("\n"));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static InputStream recurso(ConjuntoExportacao conjunto, String extensao) throws IOException {
        return new ClassPathResource("exportacao/" + conjunto.codigo() + extensao).getInputStream();
    }
}
