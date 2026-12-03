package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.port.account.PasswordAttemptPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

/** Implements the password attempt port, the basis of the sign-in throttling per account and per IP. */
@Component
public class PasswordAttemptAdapter implements PasswordAttemptPort {

    private final JdbcClient jdbc;

    public PasswordAttemptAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Own transaction: the attempt stays recorded even if the sign-in ends in an error (401). */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void register(Long userId, String ipKey) {
        jdbc.sql("INSERT INTO conta.tentativa_senha (usuario_id, ip_chave) VALUES (:u, :ip)")
                .param("u", userId)
                .param("ip", ipKey)
        .update();
    }

    @Override
    public int ofUserSince(long userId, OffsetDateTime since) {
        return jdbc.sql("SELECT count(*) FROM conta.tentativa_senha WHERE usuario_id = :u AND em >= :d")
                .param("u", userId)
                .param("d", since)
                .query(Integer.class)
        .single();
    }

    @Override
    public int forIpSince(String ipKey, OffsetDateTime since) {
        return jdbc.sql("SELECT count(*) FROM conta.tentativa_senha WHERE ip_chave = :ip AND em >= :d")
                .param("ip", ipKey)
                .param("d", since)
                .query(Integer.class)
        .single();
    }

    @Override
    public void clearForUser(long userId) {
        jdbc.sql("DELETE FROM conta.tentativa_senha WHERE usuario_id = :u")
                .param("u", userId)
        .update();
    }

    @Override
    public int deleteBefore(OffsetDateTime beforeTime) {
        return jdbc.sql("DELETE FROM conta.tentativa_senha WHERE em < :a")
                .param("a", beforeTime)
        .update();
    }
}
