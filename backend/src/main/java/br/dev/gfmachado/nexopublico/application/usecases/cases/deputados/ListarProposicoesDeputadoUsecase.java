package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.stereotype.Component;

/** Proposições de que o deputado é autor. */
@Component
public class ListarProposicoesDeputadoUsecase implements Usecase<DeputadosConsulta.FiltroAutorias, Pagina<DeputadosConsulta.Autoria>> {

    private final ConsultaDeputadosPorta porta;

    public ListarProposicoesDeputadoUsecase(ConsultaDeputadosPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<DeputadosConsulta.Autoria> executar(DeputadosConsulta.FiltroAutorias entrada) {
        return porta.autorias(entrada);
    }
}
