package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ApiKey;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Lists the account's active keys, without the secret. */
@Component
public class ListApiKeysUsecase implements Usecase<Long, List<ApiKey>> {

    private final ApiKeyPort keys;

    /** Uses the key port to read the active keys. */
    public ListApiKeysUsecase(ApiKeyPort keys) {
        this.keys = keys;
    }

    /** Returns the account's active keys, newest first. */
    @Override
    public List<ApiKey> execute(Long userId) {
        return keys.allActive(userId);
    }
}
