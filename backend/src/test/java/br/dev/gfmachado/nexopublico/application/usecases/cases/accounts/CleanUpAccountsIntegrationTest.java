package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.EmailCapture;
import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.application.service.AccountsService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Account retention (CleanUpAccountsUsecase, through AccountsService as the scheduler calls it): which accounts get
 * the inactivity notice, which are deleted, and the cutoff of each expired record. Every row is created here, one
 * hour on each side of its cutoff, and deleted at the end.
 */
class CleanUpAccountsIntegrationTest extends IntegrationTest {

    @Autowired AccountsService accounts;

    private final OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
    private final List<Long> users = new ArrayList<>();
    private final List<String> pendingEmails = new ArrayList<>();

    @AfterEach
    void deleteRows() {
        for (Long id : users) {
            jdbc.sql("DELETE FROM conta.envio_email WHERE usuario_id = :id").param("id", id).update();
            jdbc.sql("DELETE FROM conta.usuario WHERE id = :id").param("id", id).update();
        }
        for (String email : pendingEmails) {
            jdbc.sql("DELETE FROM conta.cadastro_pendente WHERE email = :e").param("e", email).update();
        }
    }

    @Test
    void inactiveAccountGetsNoticeAndIsKept() {
        String email = newEmail();
        long inactive = user(email, now.minusMonths(13), null);

        CleanUpAccountsUsecase.Summary summary = accounts.clear();

        assertThat(summary.notified()).isGreaterThanOrEqualTo(1);
        assertThat(exists(inactive)).isTrue();
        assertThat(noticeOf(inactive)).isNotNull();
        assertThat(EmailCapture.lastFor(email).orElseThrow().subject()).contains("será excluída em 30 dias");
        assertThat(jdbc.sql("SELECT tipo || ' ' || situacao FROM conta.envio_email WHERE usuario_id = :id")
                .param("id", inactive).query(String.class).list())
                .containsExactly("AVISO_INATIVIDADE ENVIADO");

        // Already notified: a second cleanup sends nothing.
        int sent = EmailCapture.SENT.size();
        accounts.clear();
        assertThat(EmailCapture.SENT).hasSize(sent);
    }

    @Test
    void notifiedAccountIsDeletedOnlyAfterDeadlineWithoutSignIn() {
        long expired = user(newEmail(), now.minusMonths(14), now.minusDays(31));
        long withinDeadline = user(newEmail(), now.minusMonths(13), now.minusDays(29));
        long signedInAfterNotice = user(newEmail(), now.minusDays(5), now.minusDays(40));
        long active = user(newEmail(), now.minusDays(1), null);
        int sent = EmailCapture.SENT.size();

        CleanUpAccountsUsecase.Summary summary = accounts.clear();

        assertThat(summary.deleted()).isGreaterThanOrEqualTo(1);
        assertThat(exists(expired)).isFalse();
        assertThat(exists(withinDeadline)).isTrue();
        assertThat(exists(signedInAfterNotice)).isTrue();
        assertThat(exists(active)).isTrue();
        assertThat(noticeOf(active)).isNull();
        assertThat(EmailCapture.SENT).hasSize(sent);
    }

    @Test
    void expiredRecordsAreRemovedByTheirCutoffs() {
        long owner = user(newEmail(), now, null);
        String oldRegistration = pendingRegistration(now.minusHours(25));
        String recentRegistration = pendingRegistration(now.minusHours(23));
        code(owner, now.minusHours(25));
        code(owner, now.minusHours(23));
        session(owner, now.minusDays(8));
        session(owner, now.minusDays(6));
        attempt(owner, now.minusHours(25));
        attempt(owner, now.minusHours(23));
        emailRecord(owner, now.minusDays(91));
        emailRecord(owner, now.minusDays(89));

        accounts.clear();

        assertThat(jdbc.sql("SELECT email FROM conta.cadastro_pendente WHERE email IN (:a, :b)")
                .param("a", oldRegistration).param("b", recentRegistration).query(String.class).list())
                .containsExactly(recentRegistration);
        assertThat(ages("SELECT expira_em FROM conta.codigo WHERE usuario_id = :id", owner)).containsExactly(23L);
        assertThat(ages("SELECT expira_em FROM conta.sessao WHERE usuario_id = :id", owner)).containsExactly(6L * 24);
        assertThat(ages("SELECT em FROM conta.tentativa_senha WHERE usuario_id = :id", owner)).containsExactly(23L);
        assertThat(ages("SELECT enviado_em FROM conta.envio_email WHERE usuario_id = :id", owner)).containsExactly(89L * 24);
        assertThat(exists(owner)).isTrue();
    }

    // ---------------------------------------------------------------- helpers

    private static String newEmail() {
        return "limpeza-" + UUID.randomUUID().toString().substring(0, 8) + "@exemplo.com";
    }

    private long user(String email, OffsetDateTime lastSignIn, OffsetDateTime notice) {
        long id = jdbc.sql("""
                        INSERT INTO conta.usuario (email, senha_hash, criado_em, ultima_entrada, aviso_inatividade_em)
                        VALUES (:e, 'hash', :c, :u, :a) RETURNING id
                        """)
                .param("e", email).param("c", now.minusYears(2)).param("u", lastSignIn).param("a", notice)
                .query(Long.class).single();
        users.add(id);
        return id;
    }

    private String pendingRegistration(OffsetDateTime expiresAt) {
        String email = newEmail();
        jdbc.sql("""
                        INSERT INTO conta.cadastro_pendente (email, email_exibicao, senha_hash, codigo_hash, expira_em,
                                                             nome, nascimento, uf, perfil, aceite_versao, aceite_em)
                        VALUES (:e, :e, 'hash', '\\x00', :x, 'Maria da Silva', DATE '1990-05-17', 'PE', 'OUTRO', '1', now())
                        """)
                .param("e", email).param("x", expiresAt).update();
        pendingEmails.add(email);
        return email;
    }

    private void code(long user, OffsetDateTime expiresAt) {
        jdbc.sql("INSERT INTO conta.codigo (usuario_id, finalidade, codigo_hash, expira_em) VALUES (:u, 'RECUPERACAO', '\\x00', :x)")
                .param("u", user).param("x", expiresAt).update();
    }

    private void session(long user, OffsetDateTime expiresAt) {
        jdbc.sql("INSERT INTO conta.sessao (token_hash, usuario_id, expira_em) VALUES (:t, :u, :x)")
                .param("t", UUID.randomUUID().toString().getBytes()).param("u", user).param("x", expiresAt).update();
    }

    private void attempt(long user, OffsetDateTime at) {
        jdbc.sql("INSERT INTO conta.tentativa_senha (usuario_id, ip_chave, em) VALUES (:u, '192.0.2.1', :a)")
                .param("u", user).param("a", at).update();
    }

    private void emailRecord(long user, OffsetDateTime at) {
        jdbc.sql("INSERT INTO conta.envio_email (usuario_id, tipo, enviado_em, situacao) VALUES (:u, 'CODIGO', :a, 'ENVIADO')")
                .param("u", user).param("a", at).update();
    }

    /** Hours between each timestamp of the user's rows and now, rounded (rows are 1 h away from their cutoffs). */
    private List<Long> ages(String sql, long user) {
        return jdbc.sql(sql).param("id", user).query(OffsetDateTime.class).list().stream()
                .map(t -> Math.round(Duration.between(t, now).toMinutes() / 60.0))
                .toList();
    }

    private boolean exists(long user) {
        return jdbc.sql("SELECT count(*) FROM conta.usuario WHERE id = :id").param("id", user).query(Integer.class).single() == 1;
    }

    private OffsetDateTime noticeOf(long user) {
        return jdbc.sql("SELECT aviso_inatividade_em FROM conta.usuario WHERE id = :id")
                .param("id", user).query(OffsetDateTime.class).list().getFirst();
    }
}
