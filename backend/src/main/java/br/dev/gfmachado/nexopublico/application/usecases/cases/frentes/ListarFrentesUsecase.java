package br.dev.gfmachado.nexopublico.application.usecases.cases.frentes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.FrentesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaFrentesPorta;
import org.springframework.stereotype.Component;

/** Frentes parlamentares da legislatura. */
@Component
public class ListarFrentesUsecase implements Usecase<FrentesConsulta.Filtro, Pagina<FrentesConsulta.Listagem>> {

    private final ConsultaFrentesPorta porta;

    public ListarFrentesUsecase(ConsultaFrentesPorta porta) {
        this.porta = porta;
    }

    @Override
    public Pagina<FrentesConsulta.Listagem> executar(FrentesConsulta.Filtro entrada) {
        return porta.listar(entrada);
    }
}
