package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.fronts.FindParliamentaryFrontUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.fronts.ListParliamentaryFrontsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** ParliamentaryFronts parlamentares. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class ParliamentaryFrontsService {

    private final ListParliamentaryFrontsUsecase list;
    private final FindParliamentaryFrontUsecase detail;

    public ParliamentaryFrontsService(ListParliamentaryFrontsUsecase list, FindParliamentaryFrontUsecase detail) {
        this.list = list;
        this.detail = detail;
    }

    public Page<ParliamentaryFrontQueries.Listing> list(ParliamentaryFrontQueries.Filter filter) {
        return list.execute(filter);
    }

    public ParliamentaryFrontQueries.Detail detail(int id) {
        return detail.execute(new FindParliamentaryFrontUsecase.Input(id));
    }
}
