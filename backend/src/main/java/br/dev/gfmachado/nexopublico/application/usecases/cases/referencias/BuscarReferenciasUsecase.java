package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaReferenciasPorta;
import org.springframework.stereotype.Component;

/** Valores válidos para os filtros da aplicação. */
@Component
public class BuscarReferenciasUsecase implements Usecase<Integer, ReferenciasConsulta.Referencias> {

    private final ConsultaReferenciasPorta porta;

    public BuscarReferenciasUsecase(ConsultaReferenciasPorta porta) {
        this.porta = porta;
    }

    @Override
    public ReferenciasConsulta.Referencias executar(Integer entrada) {
        return porta.referencias(entrada);
    }
}
