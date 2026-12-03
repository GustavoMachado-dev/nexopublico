package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import org.springframework.stereotype.Component;

/** Revokes a key of the user's own account. */
@Component
public class RevokeApiKeyUsecase implements Usecase<RevokeApiKeyUsecase.Input, Void> {

    /** Identifies the signed-in user and the id of the key to revoke. */
    public record Input(
        long userId,
        long id
    ) {}

    private final ApiKeyPort keys;

    /** Uses the key port to revoke the key. */
    public RevokeApiKeyUsecase(ApiKeyPort keys) {
        this.keys = keys;
    }

    /**
     * Revokes the key only among the user's own active keys.
     *
     * @throws ResourceNotFoundException (404) when the key is missing, already revoked or owned by
     *     another account
     */
    @Override
    public Void execute(Input p) {
        if (!keys.revoke(p.userId(), p.id())) {
            throw new ResourceNotFoundException("chave", p.id());
        }

        return null;
    }
}
