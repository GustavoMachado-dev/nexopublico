package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Códigos de verificação de contas existentes (conta.codigo): recuperação, troca de e-mail, exclusão. */
public interface CodePort {

    record Code(long id, long userId, VerificationPurpose purpose, byte[] codeHash, String datum, int attempts,
                  OffsetDateTime expiresAt) {}

    /** Grava um código novo e invalida os anteriores da mesma finalidade. */
    void create(long userId, VerificationPurpose purpose, byte[] codeHash, String datum, OffsetDateTime expiresAt);

    /** O código vigente (não usado, não expirado em {@code now}). */
    Optional<Code> inEffect(long userId, VerificationPurpose purpose, OffsetDateTime now);

    void countAttempt(long id);

    void use(long id);

    int deleteExpiredCodes(OffsetDateTime beforeTime);
}
