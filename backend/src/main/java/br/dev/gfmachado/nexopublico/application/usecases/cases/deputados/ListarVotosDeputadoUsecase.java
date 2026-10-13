package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.stereotype.Component;

/** Votos do deputado, com as orientações do partido e do Governo ao lado. */
@Component
public class ListarVotosDeputadoUsecase implements Usecase<DeputadosConsulta.FiltroVotos, Pagina<DeputadosConsulta.Voto>> {

    private final ConsultaDeputadosPorta porta;

    public ListarVotosDeputadoUsecase(ConsultaDeputadosPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<DeputadosConsulta.Voto> executar(DeputadosConsulta.FiltroVotos entrada) {
        return porta.votos(entrada);
    }
}
