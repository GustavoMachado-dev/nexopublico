package br.dev.gfmachado.nexopublico.application.usecases.cases.votacoes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotacoesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaVotacoesPorta;
import org.springframework.stereotype.Component;

/** Votações filtradas e paginadas, mais recentes primeiro. */
@Component
public class ListarVotacoesUsecase implements Usecase<VotacoesConsulta.Filtro, Pagina<VotacoesConsulta.Listagem>> {

    private final ConsultaVotacoesPorta porta;

    public ListarVotacoesUsecase(ConsultaVotacoesPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<VotacoesConsulta.Listagem> executar(VotacoesConsulta.Filtro entrada) {
        return porta.listar(entrada);
    }
}
