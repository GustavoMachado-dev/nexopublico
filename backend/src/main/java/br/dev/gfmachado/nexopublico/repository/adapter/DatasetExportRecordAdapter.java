package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportRecordPort;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

@Component
public class DatasetExportRecordAdapter implements DatasetExportRecordPort {

    private static final String COLUMNS = "conjunto, ano, arquivo, linhas, bytes, sha256, cargas, gerada_em";

    private final JdbcClient jdbc;

    public DatasetExportRecordAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void register(DatasetExport e) {
        jdbc.sql("UPDATE controle.exportacao SET atual = false WHERE conjunto = :conjunto AND ano = :ano AND atual")
                .param("conjunto", e.dataset().code()).param("ano", e.year()).update();
        jdbc.sql("""
                        INSERT INTO controle.exportacao (conjunto, ano, arquivo, linhas, bytes, sha256, cargas, gerada_em)
                        VALUES (:conjunto, :ano, :arquivo, :linhas, :bytes, :sha256, :cargas, :gerada)
                        """)
                .param("conjunto", e.dataset().code()).param("ano", e.year()).param("arquivo", e.file())
                .param("linhas", e.rows()).param("bytes", e.bytes()).param("sha256", HexFormat.of().parseHex(e.sha256()))
                .param("cargas", e.loads().toArray(Integer[]::new)).param("gerada", e.generatedAt())
                .update();
    }

    @Override
    public List<DatasetExport> allCurrent() {
        return jdbc.sql("SELECT " + COLUMNS + " FROM controle.exportacao WHERE atual ORDER BY conjunto, ano")
                .query(LINE).list().stream().filter(e -> e != null).toList();
    }

    @Override
    public Optional<DatasetExport> current(ExportDataset dataset, int year) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM controle.exportacao WHERE atual AND conjunto = :conjunto AND ano = :ano")
                .param("conjunto", dataset.code()).param("ano", year)
                .query(LINE).optional();
    }

    /** A row of a dataset that no longer exists in the code becomes null and is discarded. */
    private static final RowMapper<DatasetExport> LINE = (rs, i) -> ExportDataset.fromCode(rs.getString(1))
            .map(c -> {
                try {
                    Integer[] loads = (Integer[]) rs.getArray(7).getArray();
                    return new DatasetExport(c, rs.getInt(2), rs.getString(3), rs.getLong(4), rs.getLong(5),
                            HexFormat.of().formatHex(rs.getBytes(6)), Arrays.asList(loads),
                            rs.getObject(8, OffsetDateTime.class));
                } catch (java.sql.SQLException e) {
                    throw new IllegalStateException(e);
                }
            })
            .orElse(null);
}
