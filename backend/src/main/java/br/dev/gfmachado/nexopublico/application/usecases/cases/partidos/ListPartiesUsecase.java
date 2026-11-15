package br.dev.gfmachado.nexopublico.application.usecases.cases.partidos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.PartyQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Parties da legislatura com bancada, coesão, alinhamento com o governo e gastos. */
@Component
public class ListPartiesUsecase implements Usecase<Integer, List<PartyQueries.Listing>> {

    private final PartyQueryPort porta;

    public ListPartiesUsecase(PartyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public List<PartyQueries.Listing> executar(Integer entrada) {
        return porta.listar(entrada);
    }
}
