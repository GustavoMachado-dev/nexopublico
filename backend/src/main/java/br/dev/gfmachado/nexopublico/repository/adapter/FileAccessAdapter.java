package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.port.FileAccessPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

/** Implements the file access counting port (preview images, sitemaps, feeds), aggregated per day. */
@Component
public class FileAccessAdapter implements FileAccessPort {

    private final JdbcClient jdbc;

    /** Uses the JDBC client to write and read the daily counts. */
    public FileAccessAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Adds one request to the day's count of the kind and detail. */
    @Override
    public void register(LocalDate day, String kind, String detail) {
        jdbc.sql("""
                    INSERT INTO leitura.acessos_arquivo_dia AS a (dia, tipo, detalhe, requisicoes)
                    VALUES (:dia, :tipo, :detalhe, 1)
                    ON CONFLICT (dia, tipo, detalhe) DO UPDATE SET requisicoes = a.requisicoes + 1
                """)
                .param("dia", day)
                .param("tipo", kind)
                .param("detalhe", detail)
        .update();
    }

    /** Requests per kind and detail in the period, the most requested first within each kind. */
    @Override
    public List<OriginsAndAccesses.Access> accesses(LocalDate start, LocalDate end) {
        return jdbc.sql("""
                    SELECT tipo, detalhe, sum(requisicoes) FROM leitura.acessos_arquivo_dia
                     WHERE dia BETWEEN :inicio AND :fim
                     GROUP BY tipo, detalhe ORDER BY tipo, sum(requisicoes) DESC, detalhe
                """)
                .param("inicio", start)
                .param("fim", end)
                .query(
                    (rs, i) -> new OriginsAndAccesses.Access(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getLong(3)
                    )
                )
        .list();
    }
}
