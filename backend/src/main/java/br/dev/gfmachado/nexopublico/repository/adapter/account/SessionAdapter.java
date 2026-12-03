package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.model.UserSession;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Implements the session port: sessions stored by token hash, renewal and sign-out. */
@Component
public class SessionAdapter implements SessionPort {

    private static final RowMapper<UserSession> LINE = (rs, i) -> new UserSession(
        rs.getBytes(1), 
        rs.getLong(2),
        rs.getObject(3, OffsetDateTime.class), 
        rs.getObject(4, OffsetDateTime.class), 
        rs.getString(5)
    );

    private static final String COLUMNS = "token_hash, usuario_id, criada_em, expira_em, descricao";

    private final JdbcClient jdbc;

    public SessionAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void create(byte[] tokenHash, long userId, OffsetDateTime expiresAt, String description) {
        jdbc.sql("INSERT INTO conta.sessao (token_hash, usuario_id, expira_em, descricao) VALUES (:t, :u, :x, :d)")
                .param("t", tokenHash)
                .param("u", userId)
                .param("x", expiresAt)
                .param("d", description)
        .update();
    }

    @Override
    public Optional<UserSession> find(byte[] tokenHash) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM conta.sessao WHERE token_hash = :t")
                    .param("t", tokenHash)
                    .query(LINE)
        .optional();
    }

    @Override
    public void renew(byte[] tokenHash, OffsetDateTime expiresAt) {
        jdbc.sql("UPDATE conta.sessao SET expira_em = :x WHERE token_hash = :t")
            .param("x", expiresAt)
            .param("t", tokenHash)
        .update();
    }

    @Override
    public void close(byte[] tokenHash) {
        jdbc.sql("DELETE FROM conta.sessao WHERE token_hash = :t")
            .param("t", tokenHash)
        .update();
    }

    @Override
    public boolean closeByPrefix(long userId, String hexPrefix) {
        return jdbc.sql("DELETE FROM conta.sessao WHERE usuario_id = :u AND encode(token_hash, 'hex') LIKE :p")
                .param("u", userId)
                .param("p", hexPrefix + "%")
        .update() > 0;
    }

    @Override
    public void closeAll(long userId) {
        jdbc.sql("DELETE FROM conta.sessao WHERE usuario_id = :u")
            .param("u", userId)
        .update();
    }

    @Override
    public List<UserSession> ofUser(long userId, OffsetDateTime now) {
        return jdbc.sql("SELECT " + COLUMNS + " FROM conta.sessao WHERE usuario_id = :u AND expira_em > :agora ORDER BY criada_em DESC")
                .param("u", userId)
                .param("agora", now)
                .query(LINE)
        .list();
    }

    @Override
    public int deleteExpired(OffsetDateTime beforeTime) {
        return jdbc.sql("DELETE FROM conta.sessao WHERE expira_em < :a")
            .param("a", beforeTime)
        .update();
    }
}
