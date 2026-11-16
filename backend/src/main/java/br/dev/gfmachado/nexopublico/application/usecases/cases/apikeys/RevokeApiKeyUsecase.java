package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import org.springframework.stereotype.Component;

/** Revokes a key of the user's own account; 404 if missing, already revoked or owned by another account. */
@Component
public class RevokeApiKeyUsecase implements Usecase<RevokeApiKeyUsecase.Input, Void> {

    public record Input(long userId, long id) {}

    private final ApiKeyPort keys;

    public RevokeApiKeyUsecase(ApiKeyPort keys) {
        this.keys = keys;
    }

    @Override
    public Void execute(Input p) {
        if (!keys.revoke(p.userId(), p.id())) throw new ResourceNotFoundException("chave", p.id());
        return null;
    }
}
