package br.dev.gfmachado.nexopublico.application.usecases.cases.chaves;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ChaveApi;
import br.dev.gfmachado.nexopublico.core.port.conta.ChaveApiPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/** Chaves ativas da conta, sem o segredo. */
@Component
public class ListarChavesApiUsecase implements Usecase<Long, List<ChaveApi>> {

    private final ChaveApiPorta chaves;

    public ListarChavesApiUsecase(ChaveApiPorta chaves) {
        this.chaves = chaves;
    }

    @Override
    public List<ChaveApi> executar(Long usuarioId) {
        return chaves.ativas(usuarioId);
    }
}
