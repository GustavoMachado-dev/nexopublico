package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Verification codes for existing accounts ({@code conta.codigo}): password recovery, email change, deletion. */
public interface CodePort {

    record Code(long id, long userId, VerificationPurpose purpose, byte[] codeHash, String datum, int attempts,
                  OffsetDateTime expiresAt) {}

    /** Persists a new code and invalidates the previous ones with the same purpose. */
    void create(long userId, VerificationPurpose purpose, byte[] codeHash, String datum, OffsetDateTime expiresAt);

    /** The code in effect (unused, not expired at {@code now}). */
    Optional<Code> inEffect(long userId, VerificationPurpose purpose, OffsetDateTime now);

    void countAttempt(long id);

    void use(long id);

    int deleteExpiredCodes(OffsetDateTime beforeTime);
}
