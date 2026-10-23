package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaDeputadosPorta;
import org.springframework.stereotype.Component;

/**
 * Valores de cada métrica entre os deputados da legislatura, para comparar um deputado com todos (régua dos cartões
 * de métrica). É a mesma base das medianas da Câmara.
 */
@Component
public class BuscarDistribuicaoUsecase implements Usecase<Integer, DeputadosConsulta.Distribuicao> {

    private final ConsultaDeputadosPorta porta;

    public BuscarDistribuicaoUsecase(ConsultaDeputadosPorta porta) {
        this.porta = porta;
    }

    @Override
    public DeputadosConsulta.Distribuicao executar(Integer legislatura) {
        return porta.distribuicao(legislatura);
    }
}
