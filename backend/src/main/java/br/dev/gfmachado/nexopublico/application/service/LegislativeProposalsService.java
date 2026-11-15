package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes.FindLegislativeProposalUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes.ListLegislativeProposalsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeProposalQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Search e detalhe de proposições. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class LegislativeProposalsService {

    private final ListLegislativeProposalsUsecase listar;
    private final FindLegislativeProposalUsecase detalhe;

    public LegislativeProposalsService(ListLegislativeProposalsUsecase listar, FindLegislativeProposalUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    public Page<LegislativeProposalQueries.Listing> listar(LegislativeProposalQueries.Filter filtro) {
        return listar.executar(filtro);
    }

    /** @param cliente Chave do IP de quem pediu, para o limite de pedidos à Câmara; null se desconhecido. */
    public LegislativeProposalQueries.Detail detalhe(int id, String cliente) {
        return detalhe.executar(new FindLegislativeProposalUsecase.Input(id, cliente));
    }
}
