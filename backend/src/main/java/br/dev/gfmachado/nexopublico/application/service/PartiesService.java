package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.parties.FindPartyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.parties.ListPartiesUsecase;
import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Parties of the legislative term; the list stays cached until the next data load. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class PartiesService {

    private final ListPartiesUsecase list;
    private final FindPartyUsecase detail;

    public PartiesService(ListPartiesUsecase list, FindPartyUsecase detail) {
        this.list = list;
        this.detail = detail;
    }

    @Cacheable("partidos")
    public List<PartyQueries.Listing> list(int term) {
        return list.execute(term);
    }

    public PartyQueries.Detail detail(int id, int term) {
        return detail.execute(new FindPartyUsecase.Input(id, term));
    }
}
