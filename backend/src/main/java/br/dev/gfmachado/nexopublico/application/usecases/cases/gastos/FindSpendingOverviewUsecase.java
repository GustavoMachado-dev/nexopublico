package br.dev.gfmachado.nexopublico.application.usecases.cases.gastos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Overview dos gastos da cota: totais, série mensal, categorias, maiores deputados e partidos. */
@Component
public class FindSpendingOverviewUsecase implements Usecase<SpendingQueries.Filter, SpendingQueries.Overview> {

    static final int LIMITE_RANKING = 20;

    private final SpendingQueryPort porta;

    public FindSpendingOverviewUsecase(SpendingQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public SpendingQueries.Overview executar(SpendingQueries.Filter entrada) {
        return porta.panorama(entrada, LIMITE_RANKING);
    }
}
