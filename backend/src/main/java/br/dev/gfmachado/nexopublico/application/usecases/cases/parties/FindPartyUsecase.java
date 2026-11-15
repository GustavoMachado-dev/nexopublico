package br.dev.gfmachado.nexopublico.application.usecases.cases.parties;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.PartyQueryPort;
import org.springframework.stereotype.Component;

/** Detail do partido na legislatura: métricas, membros, entradas e saídas, bancada mês a mês. */
@Component
public class FindPartyUsecase implements Usecase<FindPartyUsecase.Input, PartyQueries.Detail> {

    public record Input(int id, int legislatura) {}

    private final PartyQueryPort port;

    public FindPartyUsecase(PartyQueryPort port) {
        this.port = port;
    }

    @Override
    public PartyQueries.Detail execute(Input pedido) {
        return port.detalhe(pedido.id(), pedido.legislatura()).orElseThrow(() -> new ResourceNotFoundException("partido", pedido.id()));
    }
}
