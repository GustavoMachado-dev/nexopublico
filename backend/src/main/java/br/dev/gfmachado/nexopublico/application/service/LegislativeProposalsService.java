package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.proposals.FindLegislativeProposalUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.proposals.ListLegislativeProposalsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Search e detalhe de proposições. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class LegislativeProposalsService {

    private final ListLegislativeProposalsUsecase list;
    private final FindLegislativeProposalUsecase detalhe;

    public LegislativeProposalsService(ListLegislativeProposalsUsecase list, FindLegislativeProposalUsecase detalhe) {
        this.list = list;
        this.detalhe = detalhe;
    }

    public Page<LegislativeProposalQueries.Listing> list(LegislativeProposalQueries.Filter filter) {
        return list.execute(filter);
    }

    /** @param client Chave do IP de quem pediu, para o limite de pedidos à Câmara; null se desconhecido. */
    public LegislativeProposalQueries.Detail detalhe(int id, String client) {
        return detalhe.execute(new FindLegislativeProposalUsecase.Input(id, client));
    }
}
