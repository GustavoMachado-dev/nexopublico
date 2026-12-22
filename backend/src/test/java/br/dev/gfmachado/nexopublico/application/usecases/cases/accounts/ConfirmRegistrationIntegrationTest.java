package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.UsageProfile;
import br.dev.gfmachado.nexopublico.core.model.UserProfile;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.PendingRegistrationPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Attempt cap of ConfirmRegistrationUsecase against the real database: wrong codes sent at the same moment by many
 * threads count at most {@value AccountCodes#ATTEMPTS} checks, and the right code still confirms a fresh
 * registration. Every row is created here and deleted at the end.
 */
class ConfirmRegistrationIntegrationTest extends IntegrationTest {

    private static final int THREADS = 16;

    @Autowired ConfirmRegistrationUsecase confirm;
    @Autowired PendingRegistrationPort pending;
    @Autowired AccountParameters parameters;

    private final List<String> emails = new ArrayList<>();

    @AfterEach
    void deleteRows() {
        for (String email : emails) {
            jdbc.sql("DELETE FROM conta.cadastro_pendente WHERE email = :e")
                .param("e", email)
            .update();
            jdbc.sql("DELETE FROM conta.usuario WHERE email = :e")
                .param("e", email)
            .update();
        }
    }

    @Test
    void concurrentWrongCodesNeverPassTheAttemptCap() throws Exception {
        String email = newEmail();
        String code = register(email);
        String wrong = code.equals("000000")
            ? "111111"
            : "000000";

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<Future<Boolean>> results = new ArrayList<>();
        try {
            for (int i = 0; i < THREADS; i++) {
                results.add(
                    pool.submit(
                        () -> {
                            start.await();
                            return rejected(email, wrong);
                        }
                    )
                );
            }
            start.countDown();
            for (Future<Boolean> result : results) {
                assertThat(result.get(30, TimeUnit.SECONDS)).isTrue();
            }
        } finally {
            pool.shutdownNow();
        }

        // Each check that reached the code comparison claimed one attempt first, so the column is the check count.
        assertThat(attempts(email)).isEqualTo(AccountCodes.ATTEMPTS);
        assertThatThrownBy(() -> confirm.execute(input(email, code))).isInstanceOf(InvalidCodeException.class);
        assertThat(attempts(email)).isEqualTo(AccountCodes.ATTEMPTS);
    }

    @Test
    void rightCodeWithinTheCapCreatesTheAccount() {
        String email = newEmail();
        String code = register(email);
        String wrong = code.equals("000000")
            ? "111111"
            : "000000";

        for (int i = 1; i < AccountCodes.ATTEMPTS; i++) {
            assertThat(rejected(email, wrong)).isTrue();
        }

        AccountSessions.OpenSession session = confirm.execute(input(email, code));

        assertThat(session.token()).isNotBlank();
        assertThat(session.user().email()).isEqualTo(email);
        assertThat(pending.find(email)).isEmpty();
    }

    // ---------------------------------------------------------------- helpers

    private String newEmail() {
        String email = "confirmacao-" + UUID.randomUUID()
            .toString()
            .substring(0, 8) + "@exemplo.com";
        emails.add(email);
        return email;
    }

    /** Saves a pending registration for the email and returns its plain code. */
    private String register(String email) {
        String code = VerificationCode.generate();
        byte[] codeHash = VerificationCode.hash(
            parameters.codesSecret(),
            VerificationPurpose.CADASTRO,
            email,
            code
        );

        pending.save(
            email,
            email,
            "hash",
            new UserProfile(
                "Maria da Silva",
                LocalDate.of(1990, 5, 17),
                "PE",
                UsageProfile.OTHER
            ),
            "1",
            codeHash,
            OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(10)
        );
        return code;
    }

    private static ConfirmRegistrationUsecase.Input input(String email, String code) {
        return new ConfirmRegistrationUsecase.Input(
            email,
            code,
            "teste"
        );
    }

    private boolean rejected(String email, String code) {
        try {
            confirm.execute(input(email, code));
            return false;
        } catch (InvalidCodeException e) {
            return true;
        }
    }

    private int attempts(String email) {
        return jdbc.sql("SELECT tentativas FROM conta.cadastro_pendente WHERE email = :e")
            .param("e", email)
            .query(Integer.class)
        .single();
    }
}
