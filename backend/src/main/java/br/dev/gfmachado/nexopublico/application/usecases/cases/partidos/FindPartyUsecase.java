package br.dev.gfmachado.nexopublico.application.usecases.cases.partidos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.PartyQueryPort;
import org.springframework.stereotype.Component;

/** Detail do partido na legislatura: métricas, membros, entradas e saídas, bancada mês a mês. */
@Component
public class FindPartyUsecase implements Usecase<FindPartyUsecase.Input, PartyQueries.Detail> {

    public record Input(int id, int legislatura) {}

    private final PartyQueryPort porta;

    public FindPartyUsecase(PartyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public PartyQueries.Detail executar(Input pedido) {
        return porta.detalhe(pedido.id(), pedido.legislatura()).orElseThrow(() -> new ResourceNotFoundException("partido", pedido.id()));
    }
}
