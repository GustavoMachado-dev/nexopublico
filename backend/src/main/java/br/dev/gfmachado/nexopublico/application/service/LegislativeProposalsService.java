package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.proposals.FindLegislativeProposalUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.proposals.ListLegislativeProposalsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Search and detail of legislative proposals. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class LegislativeProposalsService {

    private final ListLegislativeProposalsUsecase list;
    private final FindLegislativeProposalUsecase detail;

    public LegislativeProposalsService(ListLegislativeProposalsUsecase list, FindLegislativeProposalUsecase detail) {
        this.list = list;
        this.detail = detail;
    }

    public Page<LegislativeProposalQueries.Listing> list(LegislativeProposalQueries.Filter filter) {
        return list.execute(filter);
    }

    /** @param client Key of the requester's IP, for the limit of requests to the Chamber; null if unknown. */
    public LegislativeProposalQueries.Detail detail(int id, String client) {
        return detail.execute(new FindLegislativeProposalUsecase.Input(id, client));
    }
}
