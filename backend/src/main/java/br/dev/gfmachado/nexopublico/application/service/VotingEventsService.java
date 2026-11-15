package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.query.AnalyzedVotingEventDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.voting.FindVotingEventUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.voting.ListVotingEventsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Votações: lista e detalhe com coesão e dissidentes. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class VotingEventsService {

    private final ListVotingEventsUsecase list;
    private final FindVotingEventUsecase detalhe;

    public VotingEventsService(ListVotingEventsUsecase list, FindVotingEventUsecase detalhe) {
        this.list = list;
        this.detalhe = detalhe;
    }

    public Page<VotingEventQueries.Listing> list(VotingEventQueries.Filter filter) {
        return list.execute(filter);
    }

    public AnalyzedVotingEventDTO detalhe(String id) {
        return detalhe.execute(id);
    }
}
