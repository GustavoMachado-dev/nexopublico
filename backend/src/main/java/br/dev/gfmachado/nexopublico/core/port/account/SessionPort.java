package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.UserSession;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;

/** Sessões abertas (conta.sessao), pelo SHA-256 do token. */
public interface SessionPort {

    void create(byte[] tokenHash, long userId, OffsetDateTime expiresAt, String description);

    Optional<UserSession> find(byte[] tokenHash);

    void renew(byte[] tokenHash, OffsetDateTime expiresAt);

    void close(byte[] tokenHash);

    /** Encerra uma sessão do usuário pelo início do hash (o que a lista de sessões mostra); false se não achou. */
    boolean closeByPrefix(long userId, String hexPrefix);

    void closeAll(long userId);

    List<UserSession> ofUser(long userId, OffsetDateTime now);

    int deleteExpired(OffsetDateTime beforeTime);
}
