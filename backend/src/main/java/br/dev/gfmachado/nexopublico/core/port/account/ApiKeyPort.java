package br.dev.gfmachado.nexopublico.core.port.account;

import br.dev.gfmachado.nexopublico.core.model.ApiKey;

import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;

/** Personal API keys ({@code conta.chave_api}). */
public interface ApiKeyPort {

    /**
     * Stores a new key while the account has fewer than {@code limit} active keys. The account's row stays
     * locked from the check to the insert, so concurrent requests cannot go past the limit.
     *
     * @return the new key's id, or empty when the account already has {@code limit} active keys
     */
    OptionalLong create(long userId, String name, String prefix, byte[] hash, int limit);

    /** Active keys of the account, newest first. */
    List<ApiKey> allActive(long userId);

    /** Revokes an active key of the account itself; false if there is none. */
    boolean revoke(long userId, long id);

    /** Id of the active key with this hash. */
    Optional<Long> activeByHash(byte[] hash);

    void recordUsage(long id);
}
