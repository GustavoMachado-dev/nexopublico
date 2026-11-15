package br.dev.gfmachado.nexopublico.application.usecases.cases.frentes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.ParliamentaryFrontQueryPort;
import org.springframework.stereotype.Component;

/** Detail da frente parlamentar com membros e composição por partido. */
@Component
public class FindParliamentaryFrontUsecase implements Usecase<FindParliamentaryFrontUsecase.Input, ParliamentaryFrontQueries.Detail> {

    public record Input(int id) {}

    private final ParliamentaryFrontQueryPort porta;

    public FindParliamentaryFrontUsecase(ParliamentaryFrontQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public ParliamentaryFrontQueries.Detail executar(Input pedido) {
        return porta.detalhe(pedido.id()).orElseThrow(() -> new ResourceNotFoundException("frente", pedido.id()));
    }
}
