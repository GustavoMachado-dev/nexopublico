package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.DeputyQueryPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Histórico de partido, UF e situação do deputado em todas as legislaturas. */
@Component
public class FindDeputyTrajectoryUsecase implements Usecase<Integer, List<DeputyQueries.Mandate>> {

    private final DeputyQueryPort porta;

    public FindDeputyTrajectoryUsecase(DeputyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public List<DeputyQueries.Mandate> executar(Integer entrada) {
        return porta.trajetoria(entrada);
    }
}
