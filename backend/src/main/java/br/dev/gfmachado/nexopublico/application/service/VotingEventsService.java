package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.consulta.AnalyzedVotingEventDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes.FindVotingEventUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes.ListVotingEventsUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotingEventQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Votações: lista e detalhe com coesão e dissidentes. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class VotingEventsService {

    private final ListVotingEventsUsecase listar;
    private final FindVotingEventUsecase detalhe;

    public VotingEventsService(ListVotingEventsUsecase listar, FindVotingEventUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    public Page<VotingEventQueries.Listing> listar(VotingEventQueries.Filter filtro) {
        return listar.executar(filtro);
    }

    public AnalyzedVotingEventDTO detalhe(String id) {
        return detalhe.executar(id);
    }
}
