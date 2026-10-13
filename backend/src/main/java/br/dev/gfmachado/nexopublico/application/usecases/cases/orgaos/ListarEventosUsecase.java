package br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.OrgaosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaOrgaosPorta;
import org.springframework.stereotype.Component;

/** Agenda: reuniões, sessões e audiências no período. */
@Component
public class ListarEventosUsecase implements Usecase<OrgaosConsulta.FiltroEventos, Pagina<OrgaosConsulta.Evento>> {

    private final ConsultaOrgaosPorta porta;

    public ListarEventosUsecase(ConsultaOrgaosPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<OrgaosConsulta.Evento> executar(OrgaosConsulta.FiltroEventos entrada) {
        return porta.eventos(entrada);
    }
}
