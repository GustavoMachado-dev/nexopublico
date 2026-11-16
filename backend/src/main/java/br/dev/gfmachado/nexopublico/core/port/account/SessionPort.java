package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserSession;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Open sessions ({@code conta.sessao}), keyed by the token's SHA-256. */
public interface SessionPort {

    void create(byte[] tokenHash, long userId, OffsetDateTime expiresAt, String description);

    Optional<UserSession> find(byte[] tokenHash);

    void renew(byte[] tokenHash, OffsetDateTime expiresAt);

    void close(byte[] tokenHash);

    /** Closes one of the user's sessions by the start of its hash (what the session list shows); false if not found. */
    boolean closeByPrefix(long userId, String hexPrefix);

    void closeAll(long userId);

    List<UserSession> ofUser(long userId, OffsetDateTime now);

    int deleteExpired(OffsetDateTime beforeTime);
}
