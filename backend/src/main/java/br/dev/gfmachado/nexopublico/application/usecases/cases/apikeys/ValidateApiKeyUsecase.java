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
 * Id of the active API key sent in {@code X-Nexo-Chave}, or empty. 1-minute cache (hash → id), so as not to query the
 * database on every request (spec C3); the last use is recorded when the key is read from the database, that is, at
 * most once a minute. Revoking clears the cache (see ApiKeysService).
 */
@Component
public class ValidateApiKeyUsecase implements Usecase<String, Optional<Long>> {

    static final Duration CACHE_VALIDITY = Duration.ofMinutes(1);

    private final ApiKeyPort keys;
    private final Cache<String, Optional<Long>> cache = Caffeine.newBuilder()
            .expireAfterWrite(CACHE_VALIDITY)
            .maximumSize(10_000)
            .build();

    public ValidateApiKeyUsecase(ApiKeyPort keys) {
        this.keys = keys;
    }

    @Override
    public Optional<Long> execute(String key) {
        if (!GeneratedApiKey.validFormat(key)) return Optional.empty();
        byte[] hash = VerificationCode.hashToken(key);
        return cache.get(HexFormat.of().formatHex(hash), k -> {
            Optional<Long> id = keys.activeByHash(hash);
            id.ifPresent(keys::recordUsage);
            return id;
        });
    }

    public void forget() {
        cache.invalidateAll();
    }
}
