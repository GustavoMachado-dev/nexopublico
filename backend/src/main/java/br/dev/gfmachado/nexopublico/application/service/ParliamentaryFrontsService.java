package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.fronts.FindParliamentaryFrontUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.fronts.ListParliamentaryFrontsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Parliamentary fronts. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class ParliamentaryFrontsService {

    private final ListParliamentaryFrontsUsecase list;
    private final FindParliamentaryFrontUsecase detail;

    /** Receives the list and detail use cases of the fronts. */
    public ParliamentaryFrontsService(
        ListParliamentaryFrontsUsecase list,
        FindParliamentaryFrontUsecase detail
    ) {
        this.list = list;
        this.detail = detail;
    }

    /** One page of fronts matching the filter. */
    public Page<ParliamentaryFrontQueries.Listing> list(ParliamentaryFrontQueries.Filter filter) {
        return list.execute(filter);
    }

    /** Detail of a front. */
    public ParliamentaryFrontQueries.Detail detail(int id) {
        return detail.execute(new FindParliamentaryFrontUsecase.Input(id));
    }
}
