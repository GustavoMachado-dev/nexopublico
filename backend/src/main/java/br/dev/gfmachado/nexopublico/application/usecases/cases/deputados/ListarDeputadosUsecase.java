package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.stereotype.Component;

/** Lista de deputados de uma legislatura, filtrada, ordenada e paginada, com as métricas. */
@Component
public class ListarDeputadosUsecase implements Usecase<DeputadosConsulta.Filtro, Pagina<DeputadosConsulta.Listagem>> {

    private final ConsultaDeputadosPorta porta;

    public ListarDeputadosUsecase(ConsultaDeputadosPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<DeputadosConsulta.Listagem> executar(DeputadosConsulta.Filtro entrada) {
        return porta.listar(entrada);
    }
}
