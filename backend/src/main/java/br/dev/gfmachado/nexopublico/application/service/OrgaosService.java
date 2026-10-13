package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos.BuscarOrgaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos.ListarEventosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos.ListarOrgaosUsecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.OrgaosConsulta;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Órgãos (comissões etc.) e agenda de eventos. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class OrgaosService {

    private final ListarOrgaosUsecase listar;
    private final BuscarOrgaoUsecase detalhe;
    private final ListarEventosUsecase eventos;

    public OrgaosService(ListarOrgaosUsecase listar, BuscarOrgaoUsecase detalhe, ListarEventosUsecase eventos) {
        this.listar = listar;
        this.detalhe = detalhe;
        this.eventos = eventos;
    }

    public Pagina<OrgaosConsulta.Listagem> listar(OrgaosConsulta.Filtro filtro) {
        return listar.executar(filtro);
    }

    public OrgaosConsulta.Detalhe detalhe(int id, int ano) {
        return detalhe.executar(new BuscarOrgaoUsecase.Pedido(id, ano));
    }

    public Pagina<OrgaosConsulta.Evento> eventos(OrgaosConsulta.FiltroEventos filtro) {
        return eventos.executar(filtro);
    }
}
