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

    /**
     * Counts one attempt on an unused code while it has fewer than {@code limit} attempts. The check and the
     * increment are a single statement, so concurrent attempts cannot go past the limit.
     *
     * @return false when the code is already used or out of attempts
     */
    boolean claimAttempt(long id, int limit);

    /**
     * Marks an unused code as used. Of several concurrent calls for the same code, only one succeeds.
     *
     * @return false when the code was already used
     */
    boolean use(long id);

    int deleteExpiredCodes(OffsetDateTime beforeTime);
}
