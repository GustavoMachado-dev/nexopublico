package br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.LegislativeBodyQueryPort;
import org.springframework.stereotype.Component;

/** Detail do órgão: membros atuais, reuniões e presença no ano, proposições paradas. */
@Component
public class FindLegislativeBodyUsecase implements Usecase<FindLegislativeBodyUsecase.Input, LegislativeBodyQueries.Detail> {

    public record Input(int id, int ano) {}

    private final LegislativeBodyQueryPort porta;

    public FindLegislativeBodyUsecase(LegislativeBodyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public LegislativeBodyQueries.Detail executar(Input pedido) {
        return porta.detalhe(pedido.id(), pedido.ano()).orElseThrow(() -> new ResourceNotFoundException("órgão", pedido.id()));
    }
}
