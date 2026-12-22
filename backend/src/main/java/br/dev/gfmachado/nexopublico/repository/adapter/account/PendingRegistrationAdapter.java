package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.port.account.PendingRegistrationPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import br.dev.gfmachado.nexopublico.core.model.UsageProfile;
import br.dev.gfmachado.nexopublico.core.model.UserProfile;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;

/** Implements the pending registration port: registrations waiting for the e-mail code. */
@Component
public class PendingRegistrationAdapter implements PendingRegistrationPort {

    private final JdbcClient jdbc;

    public PendingRegistrationAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(
        String emailKey,
        String email,
        String passwordHash,
        UserProfile profile,
        String acceptanceVersion,
        byte[] codeHash,
        OffsetDateTime expiresAt
    ) {
        jdbc.sql("""
                        INSERT INTO conta.cadastro_pendente (email, email_exibicao, senha_hash, nome, nascimento, uf, perfil,
                                                             aceite_versao, aceite_em, codigo_hash, expira_em)
                        VALUES (:c, :e, :s, :n, :d, :u, :p, :v, now(), :h, :x)
                        ON CONFLICT (email) DO UPDATE SET email_exibicao = EXCLUDED.email_exibicao,
                            senha_hash = EXCLUDED.senha_hash, nome = EXCLUDED.nome, nascimento = EXCLUDED.nascimento,
                            uf = EXCLUDED.uf, perfil = EXCLUDED.perfil, aceite_versao = EXCLUDED.aceite_versao,
                            aceite_em = EXCLUDED.aceite_em, codigo_hash = EXCLUDED.codigo_hash, tentativas = 0,
                            expira_em = EXCLUDED.expira_em
                """)
                .param("c", emailKey)
                .param("e", email)
                .param("s", passwordHash)
                .param("n", profile.name())
                .param("d", profile.birth())
                .param("u", profile.stateCode())
                .param("p", profile.profile().code())
                .param("v", acceptanceVersion)
                .param("h", codeHash)
                .param("x", expiresAt)
        .update();
    }

    @Override
    public Optional<Pending> find(String emailKey) {
        return jdbc.sql("""
                        SELECT email, email_exibicao, senha_hash, nome, nascimento, uf, perfil, aceite_versao, aceite_em,
                               codigo_hash, tentativas, expira_em
                          FROM conta.cadastro_pendente WHERE email = :c
                        """)
                .param("c", emailKey)
                .query(
                    (rs, i) -> new Pending(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getString(3),
                        new UserProfile(
                            rs.getString(4),
                            rs.getObject(5, LocalDate.class),
                            rs.getString(6),
                            UsageProfile.fromCode(rs.getString(7))
                        ),
                        rs.getString(8),
                        rs.getObject(9, OffsetDateTime.class),
                        rs.getBytes(10),
                        rs.getInt(11),
                        rs.getObject(12, OffsetDateTime.class)
                    )
                )
        .optional();
    }

    @Override
    public boolean claimAttempt(String emailKey, int limit) {
        return jdbc.sql("""
                        UPDATE conta.cadastro_pendente SET tentativas = tentativas + 1
                         WHERE email = :c AND tentativas < :limite
                    """)
                    .param("c", emailKey)
                    .param("limite", limit)
        .update() == 1;
    }

    @Override
    public void delete(String emailKey) {
        jdbc.sql("DELETE FROM conta.cadastro_pendente WHERE email = :c")
            .param("c", emailKey)
        .update();
    }

    @Override
    public int deleteExpiredCodes(OffsetDateTime beforeTime) {
        return jdbc.sql("DELETE FROM conta.cadastro_pendente WHERE expira_em < :a").param("a", beforeTime).update();
    }
}
