package br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.OrgaosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaOrgaosPorta;
import org.springframework.stereotype.Component;

/** Órgãos (comissões etc.) filtrados e paginados. */
@Component
public class ListarOrgaosUsecase implements Usecase<OrgaosConsulta.Filtro, Pagina<OrgaosConsulta.Listagem>> {

    private final ConsultaOrgaosPorta porta;

    public ListarOrgaosUsecase(ConsultaOrgaosPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<OrgaosConsulta.Listagem> executar(OrgaosConsulta.Filtro entrada) {
        return porta.listar(entrada);
    }
}
