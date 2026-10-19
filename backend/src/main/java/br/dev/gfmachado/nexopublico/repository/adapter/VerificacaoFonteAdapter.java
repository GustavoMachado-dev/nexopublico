package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.VerificacaoFonte;
import br.dev.gfmachado.nexopublico.core.port.VerificacaoFontePorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class VerificacaoFonteAdapter implements VerificacaoFontePorta {

    private static final String COLUNAS = "alvo, verificada_em, ok, status_http, latencia_ms, publicado_em, detalhe";

    private final JdbcClient jdbc;

    public VerificacaoFonteAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void registrar(VerificacaoFonte v) {
        jdbc.sql("INSERT INTO controle.verificacao_fonte (" + COLUNAS + ") VALUES (:alvo, :em, :ok, :status, :latencia, :publicado, :detalhe)")
                .param("alvo", v.alvo().name())
                .param("em", v.verificadaEm())
                .param("ok", v.ok())
                .param("status", v.statusHttp())
                .param("latencia", v.latenciaMs())
                .param("publicado", v.publicadoEm())
                .param("detalhe", v.detalhe())
                .update();
    }

    @Override
    public List<VerificacaoFonte> recentes(VerificacaoFonte.Alvo alvo, int limite) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM controle.verificacao_fonte WHERE alvo = :alvo ORDER BY verificada_em DESC LIMIT :limite")
                .param("alvo", alvo.name())
                .param("limite", limite)
                .query((rs, i) -> ler(rs)).list();
    }

    @Override
    public Optional<VerificacaoFonte> ultimaOk(VerificacaoFonte.Alvo alvo) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM controle.verificacao_fonte WHERE alvo = :alvo AND ok ORDER BY verificada_em DESC LIMIT 1")
                .param("alvo", alvo.name())
                .query((rs, i) -> ler(rs)).optional();
    }

    @Override
    public void apagarAntesDe(OffsetDateTime limite) {
        jdbc.sql("DELETE FROM controle.verificacao_fonte WHERE verificada_em < :limite").param("limite", limite).update();
    }

    private static VerificacaoFonte ler(ResultSet rs) throws SQLException {
        return new VerificacaoFonte(VerificacaoFonte.Alvo.valueOf(rs.getString(1)), rs.getObject(2, OffsetDateTime.class),
                rs.getBoolean(3), (Integer) rs.getObject(4, Integer.class), (Integer) rs.getObject(5, Integer.class),
                rs.getObject(6, OffsetDateTime.class), rs.getString(7));
    }
}
