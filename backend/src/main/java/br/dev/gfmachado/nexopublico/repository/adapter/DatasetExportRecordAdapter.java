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

    private static final String COLUNAS = "conjunto, ano, arquivo, linhas, bytes, sha256, cargas, gerada_em";

    private final JdbcClient jdbc;

    public DatasetExportRecordAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void registrar(DatasetExport e) {
        jdbc.sql("UPDATE controle.exportacao SET atual = false WHERE conjunto = :conjunto AND ano = :ano AND atual")
                .param("conjunto", e.conjunto().codigo()).param("ano", e.ano()).update();
        jdbc.sql("""
                        INSERT INTO controle.exportacao (conjunto, ano, arquivo, linhas, bytes, sha256, cargas, gerada_em)
                        VALUES (:conjunto, :ano, :arquivo, :linhas, :bytes, :sha256, :cargas, :gerada)
                        """)
                .param("conjunto", e.conjunto().codigo()).param("ano", e.ano()).param("arquivo", e.arquivo())
                .param("linhas", e.linhas()).param("bytes", e.bytes()).param("sha256", HexFormat.of().parseHex(e.sha256()))
                .param("cargas", e.cargas().toArray(Integer[]::new)).param("gerada", e.geradaEm())
                .update();
    }

    @Override
    public List<DatasetExport> atuais() {
        return jdbc.sql("SELECT " + COLUNAS + " FROM controle.exportacao WHERE atual ORDER BY conjunto, ano")
                .query(LINHA).list().stream().filter(e -> e != null).toList();
    }

    @Override
    public Optional<DatasetExport> atual(ExportDataset conjunto, int ano) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM controle.exportacao WHERE atual AND conjunto = :conjunto AND ano = :ano")
                .param("conjunto", conjunto.codigo()).param("ano", ano)
                .query(LINHA).optional();
    }

    /** Row de um conjunto que deixou de existir no código vira null e é descartada. */
    private static final RowMapper<DatasetExport> LINHA = (rs, i) -> ExportDataset.doCodigo(rs.getString(1))
            .map(c -> {
                try {
                    Integer[] cargas = (Integer[]) rs.getArray(7).getArray();
                    return new DatasetExport(c, rs.getInt(2), rs.getString(3), rs.getLong(4), rs.getLong(5),
                            HexFormat.of().formatHex(rs.getBytes(6)), Arrays.asList(cargas),
                            rs.getObject(8, OffsetDateTime.class));
                } catch (java.sql.SQLException e) {
                    throw new IllegalStateException(e);
                }
            })
            .orElse(null);
}
