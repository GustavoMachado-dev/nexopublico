package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos.FindLegislativeBodyUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos.ListLegislativeEventsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos.ListLegislativeBodiesUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeBodyQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Órgãos (comissões etc.) e agenda de eventos. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class LegislativeBodiesService {

    private final ListLegislativeBodiesUsecase listar;
    private final FindLegislativeBodyUsecase detalhe;
    private final ListLegislativeEventsUsecase eventos;

    public LegislativeBodiesService(ListLegislativeBodiesUsecase listar, FindLegislativeBodyUsecase detalhe, ListLegislativeEventsUsecase eventos) {
        this.listar = listar;
        this.detalhe = detalhe;
        this.eventos = eventos;
    }

    public Page<LegislativeBodyQueries.Listing> listar(LegislativeBodyQueries.Filter filtro) {
        return listar.executar(filtro);
    }

    public LegislativeBodyQueries.Detail detalhe(int id, int ano) {
        return detalhe.executar(new FindLegislativeBodyUsecase.Input(id, ano));
    }

    public Page<LegislativeBodyQueries.LegislativeEvent> eventos(LegislativeBodyQueries.LegislativeEventFilter filtro) {
        return eventos.executar(filtro);
    }
}
