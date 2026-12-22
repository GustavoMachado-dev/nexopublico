package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserProfile;

import java.time.OffsetDateTime;
import java.util.Optional;

/** Registrations awaiting the code ({@code conta.cadastro_pendente}). One per email; a new request overwrites it. */
public interface PendingRegistrationPort {

    record Pending(String emailKey, String email, String passwordHash, UserProfile profile, String acceptanceVersion,
                    OffsetDateTime acceptedAt, byte[] codeHash, int attempts, OffsetDateTime expiresAt) {}

    void save(String emailKey, String email, String passwordHash, UserProfile profile, String acceptanceVersion, byte[] codeHash,
                OffsetDateTime expiresAt);

    Optional<Pending> find(String emailKey);

    /**
     * Counts one attempt on the registration while it has fewer than {@code limit} attempts. The check and the
     * increment are a single statement, so concurrent attempts cannot go past the limit.
     *
     * @return false when the registration is gone or out of attempts
     */
    boolean claimAttempt(String emailKey, int limit);

    void delete(String emailKey);

    int deleteExpiredCodes(OffsetDateTime beforeTime);
}
