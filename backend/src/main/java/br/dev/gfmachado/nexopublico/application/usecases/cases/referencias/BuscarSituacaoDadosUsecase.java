package br.dev.gfmachado.nexopublico.application.usecases.cases.referencias;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaReferenciasPorta;
import org.springframework.stereotype.Component;

/** Quando cada conjunto de dados foi atualizado e quanto há no banco. */
@Component
public class BuscarSituacaoDadosUsecase implements Usecase<Void, ReferenciasConsulta.SituacaoDados> {

    private final ConsultaReferenciasPorta porta;

    public BuscarSituacaoDadosUsecase(ConsultaReferenciasPorta porta) {
        this.porta = porta;
    }

    @Override
    public ReferenciasConsulta.SituacaoDados executar(Void entrada) {
        return porta.situacaoDados();
    }
}
