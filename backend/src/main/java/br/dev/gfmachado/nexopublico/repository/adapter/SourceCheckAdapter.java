package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.port.SourceCheckPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class SourceCheckAdapter implements SourceCheckPort {

    private static final String COLUMNS = "alvo, verificada_em, ok, status_http, latencia_ms, publicado_em, detalhe";

    private final JdbcClient jdbc;

    public SourceCheckAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void register(SourceCheck v) {
        jdbc.sql("INSERT INTO controle.verificacao_fonte (" + COLUMNS + ") VALUES (:alvo, :em, :ok, :status, :latencia, :publicado, :detalhe)")
                .param("alvo", v.target().code())
                .param("em", v.verifiedAt())
                .param("ok", v.ok())
                .param("status", v.httpStatus())
                .param("latencia", v.latencyMs())
                .param("publicado", v.publishedAt())
                .param("detalhe", v.detail())
                .update();
    }

    @Override
    public List<SourceCheck> recent(SourceCheck.Target target, int limit) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM controle.verificacao_fonte WHERE alvo = :alvo ORDER BY verificada_em DESC LIMIT :limite")
                .param("alvo", target.code())
                .param("limite", limit)
                .query((rs, i) -> read(rs)).list();
    }

    @Override
    public Optional<SourceCheck> lastOk(SourceCheck.Target target) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM controle.verificacao_fonte WHERE alvo = :alvo AND ok ORDER BY verificada_em DESC LIMIT 1")
                .param("alvo", target.code())
                .query((rs, i) -> read(rs)).optional();
    }

    @Override
    public void deleteBefore(OffsetDateTime limit) {
        jdbc.sql("DELETE FROM controle.verificacao_fonte WHERE verificada_em < :limite").param("limite", limit).update();
    }

    private static SourceCheck read(ResultSet rs) throws SQLException {
        return new SourceCheck(SourceCheck.Target.fromCode(rs.getString(1)), rs.getObject(2, OffsetDateTime.class),
                rs.getBoolean(3), (Integer) rs.getObject(4, Integer.class), (Integer) rs.getObject(5, Integer.class),
                rs.getObject(6, OffsetDateTime.class), rs.getString(7));
    }
}
