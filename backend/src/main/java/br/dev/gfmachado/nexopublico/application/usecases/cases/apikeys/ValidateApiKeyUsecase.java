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
 * Id da chave de API ativa enviada em X-Nexo-Chave, ou vazio. Cache de 1 minuto (hash → id), para não consultar o
 * banco a cada requisição (spec C3); o último uso é gravado quando a chave é lida do banco, isto é, no máximo
 * uma vez por minuto. Revogar limpa o cache (ver ApiKeysService).
 */
@Component
public class ValidateApiKeyUsecase implements Usecase<String, Optional<Long>> {

    static final Duration VALIDADE_CACHE = Duration.ofMinutes(1);

    private final ApiKeyPort chaves;
    private final Cache<String, Optional<Long>> cache = Caffeine.newBuilder()
            .expireAfterWrite(VALIDADE_CACHE)
            .maximumSize(10_000)
            .build();

    public ValidateApiKeyUsecase(ApiKeyPort chaves) {
        this.chaves = chaves;
    }

    @Override
    public Optional<Long> executar(String chave) {
        if (!GeneratedApiKey.formatoValido(chave)) return Optional.empty();
        byte[] hash = VerificationCode.hashToken(chave);
        return cache.get(HexFormat.of().formatHex(hash), k -> {
            Optional<Long> id = chaves.ativaPorHash(hash);
            id.ifPresent(chaves::registrarUso);
            return id;
        });
    }

    public void esquecer() {
        cache.invalidateAll();
    }
}
