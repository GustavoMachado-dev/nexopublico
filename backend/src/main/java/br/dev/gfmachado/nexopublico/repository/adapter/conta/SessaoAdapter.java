package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.model.SessaoUsuario;
import br.dev.gfmachado.nexopublico.core.port.conta.SessaoPorta;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

@Component
public class SessaoAdapter implements SessaoPorta {

    private static final RowMapper<SessaoUsuario> LINHA = (rs, i) -> new SessaoUsuario(rs.getBytes(1), rs.getLong(2),
            rs.getObject(3, OffsetDateTime.class), rs.getObject(4, OffsetDateTime.class), rs.getString(5));
    private static final String COLUNAS = "token_hash, usuario_id, criada_em, expira_em, descricao";

    private final JdbcClient jdbc;

    public SessaoAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void criar(byte[] tokenHash, long usuarioId, OffsetDateTime expiraEm, String descricao) {
        jdbc.sql("INSERT INTO conta.sessao (token_hash, usuario_id, expira_em, descricao) VALUES (:t, :u, :x, :d)")
                .param("t", tokenHash).param("u", usuarioId).param("x", expiraEm).param("d", descricao).update();
    }

    @Override
    public Optional<SessaoUsuario> buscar(byte[] tokenHash) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.sessao WHERE token_hash = :t").param("t", tokenHash)
                .query(LINHA).optional();
    }

    @Override
    public void renovar(byte[] tokenHash, OffsetDateTime expiraEm) {
        jdbc.sql("UPDATE conta.sessao SET expira_em = :x WHERE token_hash = :t").param("x", expiraEm).param("t", tokenHash).update();
    }

    @Override
    public void encerrar(byte[] tokenHash) {
        jdbc.sql("DELETE FROM conta.sessao WHERE token_hash = :t").param("t", tokenHash).update();
    }

    @Override
    public boolean encerrarPorPrefixo(long usuarioId, String prefixoHex) {
        return jdbc.sql("DELETE FROM conta.sessao WHERE usuario_id = :u AND encode(token_hash, 'hex') LIKE :p")
                .param("u", usuarioId).param("p", prefixoHex + "%").update() > 0;
    }

    @Override
    public void encerrarTodas(long usuarioId) {
        jdbc.sql("DELETE FROM conta.sessao WHERE usuario_id = :u").param("u", usuarioId).update();
    }

    @Override
    public List<SessaoUsuario> doUsuario(long usuarioId, OffsetDateTime agora) {
        return jdbc.sql("SELECT " + COLUNAS + " FROM conta.sessao WHERE usuario_id = :u AND expira_em > :agora ORDER BY criada_em DESC")
                .param("u", usuarioId).param("agora", agora).query(LINHA).list();
    }

    @Override
    public int apagarExpiradas(OffsetDateTime antesDe) {
        return jdbc.sql("DELETE FROM conta.sessao WHERE expira_em < :a").param("a", antesDe).update();
    }
}
