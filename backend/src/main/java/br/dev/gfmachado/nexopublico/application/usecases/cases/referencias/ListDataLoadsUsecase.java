package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.ReferencesQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Cargas mais recentes (controle.carga), para administração. */
@Component
public class ListDataLoadsUsecase implements Usecase<Integer, List<ReferenceQueries.DataLoad>> {

    private final ReferencesQueryPort porta;

    public ListDataLoadsUsecase(ReferencesQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public List<ReferenceQueries.DataLoad> executar(Integer entrada) {
        return porta.cargasRecentes(entrada);
    }
}
