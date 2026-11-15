package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.DeputyQueryPort;
import org.springframework.stereotype.Component;

/**
 * Valores de cada métrica entre os deputados da legislatura, para comparar um deputado com todos (régua dos cartões
 * de métrica). É a mesma base das medianas da Câmara.
 */
@Component
public class FindDistributionUsecase implements Usecase<Integer, DeputyQueries.Distribution> {

    private final DeputyQueryPort porta;

    public FindDistributionUsecase(DeputyQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public DeputyQueries.Distribution executar(Integer legislatura) {
        return porta.distribuicao(legislatura);
    }
}
