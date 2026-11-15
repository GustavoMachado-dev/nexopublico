package br.dev.gfmachado.nexopublico.application.usecases.cases.apikeys;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ApiKey;
import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Chaves ativas da conta, sem o segredo. */
@Component
public class ListApiKeysUsecase implements Usecase<Long, List<ApiKey>> {

    private final ApiKeyPort chaves;

    public ListApiKeysUsecase(ApiKeyPort chaves) {
        this.chaves = chaves;
    }

    @Override
    public List<ApiKey> executar(Long usuarioId) {
        return chaves.ativas(usuarioId);
    }
}
