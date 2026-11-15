package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.stereotype.Component;

/**
 * Valores de cada métrica entre os deputados da legislatura, para comparar um deputado com todos (régua dos cartões
 * de métrica). É a mesma base das medianas da Câmara.
 */
@Component
public class FindDistributionUsecase implements Usecase<Integer, DeputyQueries.Distribution> {

    private final DeputyQueryPort port;

    public FindDistributionUsecase(DeputyQueryPort port) {
        this.port = port;
    }

    @Override
    public DeputyQueries.Distribution execute(Integer legislatura) {
        return port.distribution(legislatura);
    }
}
