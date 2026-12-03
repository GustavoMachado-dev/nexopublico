package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import br.dev.gfmachado.nexopublico.core.rule.GeneratedApiKey;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Resolves the API key sent in {@code X-Nexo-Chave} to the id of the active key. A 1-minute
 * cache (hash → id) avoids a database query on every request (spec C3). The last use is
 * recorded when the key is read from the database, so at most once a minute. Revoking a key
 * clears the cache (see ApiKeysService).
 */
@Component
public class ValidateApiKeyUsecase implements Usecase<String, Optional<Long>> {

    /** How long a lookup stays cached, which also spaces the last-use records. */
    static final Duration CACHE_VALIDITY = Duration.ofMinutes(1);

    private final ApiKeyPort keys;

    /** Active key id by hex hash. Empty results are cached too, so an unknown key reaches the database at most once a minute. */
    private final Cache<String, Optional<Long>> cache = (Caffeine.newBuilder()
        .expireAfterWrite(CACHE_VALIDITY)
        .maximumSize(10_000)
        .build()
    );

    /** Uses the key port to look up keys and record their use. */
    public ValidateApiKeyUsecase(ApiKeyPort keys) {
        this.keys = keys;
    }

    /**
     * Checks the key format before the cached lookup by the key's hash.
     *
     * @return the id of the active key, or empty for a malformed, unknown or revoked key
     */
    @Override
    public Optional<Long> execute(String key) {
        if (!GeneratedApiKey.validFormat(key)) {
            return Optional.empty();
        }

        byte[] hash = VerificationCode.hashToken(key);
        String cacheKey = HexFormat.of().formatHex(hash);
        return cache.get(cacheKey, k -> {
            Optional<Long> id = keys.activeByHash(hash);
            id.ifPresent(keys::recordUsage);
            return id;
        });
    }

    /** Clears the cache, so a revoked key stops being accepted at once. */
    public void forget() {
        cache.invalidateAll();
    }
}
