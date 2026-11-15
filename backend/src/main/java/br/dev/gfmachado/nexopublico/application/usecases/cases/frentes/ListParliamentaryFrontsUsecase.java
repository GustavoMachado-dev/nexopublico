package br.dev.gfmachado.nexopublico.application.usecases.cases.frentes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.ParliamentaryFrontQueryPort;
import org.springframework.stereotype.Component;

/** ParliamentaryFronts parlamentares da legislatura. */
@Component
public class ListParliamentaryFrontsUsecase implements Usecase<ParliamentaryFrontQueries.Filter, Page<ParliamentaryFrontQueries.Listing>> {

    private final ParliamentaryFrontQueryPort porta;

    public ListParliamentaryFrontsUsecase(ParliamentaryFrontQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<ParliamentaryFrontQueries.Listing> executar(ParliamentaryFrontQueries.Filter entrada) {
        return porta.listar(entrada);
    }
}
