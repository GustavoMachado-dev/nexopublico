package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Optional;

@Component
public class CodeAdapter implements CodePort {

    private final JdbcClient jdbc;

    public CodeAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void create(long userId, VerificationPurpose purpose, byte[] codeHash, String datum, OffsetDateTime expiresAt) {
        jdbc.sql("DELETE FROM conta.codigo WHERE usuario_id = :u AND finalidade = :f")
                .param("u", userId).param("f", purpose.name()).update();
        jdbc.sql("""
                        INSERT INTO conta.codigo (usuario_id, finalidade, codigo_hash, dado, expira_em)
                        VALUES (:u, :f, :h, :d, :x)
                        """)
                .param("u", userId).param("f", purpose.name()).param("h", codeHash).param("d", datum)
                .param("x", expiresAt).update();
    }

    @Override
    public Optional<Code> inEffect(long userId, VerificationPurpose purpose, OffsetDateTime now) {
        return jdbc.sql("""
                        SELECT id, usuario_id, finalidade, codigo_hash, dado, tentativas, expira_em FROM conta.codigo
                         WHERE usuario_id = :u AND finalidade = :f AND usado_em IS NULL AND expira_em > :agora
                         ORDER BY id DESC LIMIT 1
                        """)
                .param("u", userId).param("f", purpose.name()).param("agora", now)
                .query((rs, i) -> new Code(rs.getLong(1), rs.getLong(2), VerificationPurpose.valueOf(rs.getString(3)),
                        rs.getBytes(4), rs.getString(5), rs.getInt(6), rs.getObject(7, OffsetDateTime.class)))
                .optional();
    }

    @Override
    public void countAttempt(long id) {
        jdbc.sql("UPDATE conta.codigo SET tentativas = tentativas + 1 WHERE id = :id").param("id", id).update();
    }

    @Override
    public void use(long id) {
        jdbc.sql("UPDATE conta.codigo SET usado_em = now() WHERE id = :id").param("id", id).update();
    }

    @Override
    public int deleteExpiredCodes(OffsetDateTime beforeTime) {
        return jdbc.sql("DELETE FROM conta.codigo WHERE expira_em < :a").param("a", beforeTime).update();
    }
}
