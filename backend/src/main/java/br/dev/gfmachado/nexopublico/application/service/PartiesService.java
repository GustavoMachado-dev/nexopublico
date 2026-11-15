package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.partidos.FindPartyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.partidos.ListPartiesUsecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartyQueries;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Parties da legislatura; a lista fica em cache até a próxima carga. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class PartiesService {

    private final ListPartiesUsecase listar;
    private final FindPartyUsecase detalhe;

    public PartiesService(ListPartiesUsecase listar, FindPartyUsecase detalhe) {
        this.listar = listar;
        this.detalhe = detalhe;
    }

    @Cacheable("partidos")
    public List<PartyQueries.Listing> listar(int legislatura) {
        return listar.executar(legislatura);
    }

    public PartyQueries.Detail detalhe(int id, int legislatura) {
        return detalhe.executar(new FindPartyUsecase.Input(id, legislatura));
    }
}
