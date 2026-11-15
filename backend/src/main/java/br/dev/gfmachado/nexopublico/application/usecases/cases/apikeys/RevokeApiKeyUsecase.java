package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import org.springframework.stereotype.Component;

/** Revoga uma chave da própria conta; 404 se não existe, já foi revogada ou é de outra conta. */
@Component
public class RevokeApiKeyUsecase implements Usecase<RevokeApiKeyUsecase.Input, Void> {

    public record Input(long usuarioId, long id) {}

    private final ApiKeyPort chaves;

    public RevokeApiKeyUsecase(ApiKeyPort chaves) {
        this.chaves = chaves;
    }

    @Override
    public Void executar(Input p) {
        if (!chaves.revogar(p.usuarioId(), p.id())) throw new ResourceNotFoundException("chave", p.id());
        return null;
    }
}
