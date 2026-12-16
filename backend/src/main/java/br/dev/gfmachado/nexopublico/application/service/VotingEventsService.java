package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.query.AnalyzedVotingEventDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.voting.FindVotingEventUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.voting.ListVotingEventsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Voting events: list and detail with cohesion and dissenters. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class VotingEventsService {

    private final ListVotingEventsUsecase list;
    private final FindVotingEventUsecase detail;

    /** Receives the list and detail use cases of the voting events. */
    public VotingEventsService(ListVotingEventsUsecase list, FindVotingEventUsecase detail) {
        this.list = list;
        this.detail = detail;
    }

    /** One page of voting events matching the filter; cached when there is no text search (free text). */
    @Cacheable(
        value = "votacoes-lista",
        condition = "#filter.search() == null || #filter.search().isBlank()"
    )
    public Page<VotingEventQueries.Listing> list(VotingEventQueries.Filter filter) {
        return list.execute(filter);
    }

    /** Detail of a voting event, with cohesion and dissenters, cached until the next data load. */
    @Cacheable("votacao")
    public AnalyzedVotingEventDTO detail(String id) {
        return detail.execute(id);
    }
}
