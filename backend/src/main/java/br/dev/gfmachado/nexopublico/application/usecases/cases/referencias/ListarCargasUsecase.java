package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaReferenciasPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/** Cargas mais recentes (controle.carga), para administração. */
@Component
public class ListarCargasUsecase implements Usecase<Integer, List<ReferenciasConsulta.Carga>> {

    private final ConsultaReferenciasPorta porta;

    public ListarCargasUsecase(ConsultaReferenciasPorta porta) {
        this.porta = porta;
    }

    @Override
    public List<ReferenciasConsulta.Carga> executar(Integer entrada) {
        return porta.cargasRecentes(entrada);
    }
}
