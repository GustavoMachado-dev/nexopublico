package br.dev.gfmachado.nexopublico.application.usecases.cases.proposicoes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.ProposicoesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaProposicoesPorta;
import org.springframework.stereotype.Component;

/** Busca de proposições por texto e filtros. */
@Component
public class ListarProposicoesUsecase implements Usecase<ProposicoesConsulta.Filtro, Pagina<ProposicoesConsulta.Listagem>> {

    private final ConsultaProposicoesPorta porta;

    public ListarProposicoesUsecase(ConsultaProposicoesPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<ProposicoesConsulta.Listagem> executar(ProposicoesConsulta.Filtro entrada) {
        return porta.listar(entrada);
    }
}
