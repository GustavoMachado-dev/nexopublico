package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.frentes.FindParliamentaryFrontUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.frentes.ListParliamentaryFrontsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.ParliamentaryFrontQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ParliamentaryFronts parlamentares. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class ParliamentaryFrontsService {

    private final ListParliamentaryFrontsUsecase listar;
    private final FindParliamentaryFrontUsecase detalhe;

    public ParliamentaryFrontsService(ListParliamentaryFrontsUsecase listar, FindParliamentaryFrontUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    public Page<ParliamentaryFrontQueries.Listing> listar(ParliamentaryFrontQueries.Filter filtro) {
        return listar.executar(filtro);
    }

    public ParliamentaryFrontQueries.Detail detalhe(int id) {
        return detalhe.executar(new FindParliamentaryFrontUsecase.Input(id));
    }
}
