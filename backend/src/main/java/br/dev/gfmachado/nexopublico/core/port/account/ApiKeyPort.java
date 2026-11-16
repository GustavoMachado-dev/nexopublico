package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.ApiKey;

import java.util.List;
import java.util.Optional;

/** Personal API keys ({@code conta.chave_api}). */
public interface ApiKeyPort {

    long create(long userId, String name, String prefix, byte[] hash);

    /** Active keys of the account, newest first. */
    List<ApiKey> allActive(long userId);

    /** Revokes an active key of the account itself; false if there is none. */
    boolean revoke(long userId, long id);

    /** Id of the active key with this hash. */
    Optional<Long> activeByHash(byte[] hash);

    void recordUsage(long id);
}
