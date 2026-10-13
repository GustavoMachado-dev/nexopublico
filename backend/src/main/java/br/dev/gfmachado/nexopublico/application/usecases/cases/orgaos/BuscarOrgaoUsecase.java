package br.dev.gfmachado.nexopublico.application.usecases.cases.orgaos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.OrgaosConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaOrgaosPorta;
import org.springframework.stereotype.Component;

/** Detalhe do órgão: membros atuais, reuniões e presença no ano, proposições paradas. */
@Component
public class BuscarOrgaoUsecase implements Usecase<BuscarOrgaoUsecase.Pedido, OrgaosConsulta.Detalhe> {

    public record Pedido(int id, int ano) {}

    private final ConsultaOrgaosPorta porta;

    public BuscarOrgaoUsecase(ConsultaOrgaosPorta porta) {
        this.porta = porta;
    }

    @Override
    public OrgaosConsulta.Detalhe executar(Pedido pedido) {
        return porta.detalhe(pedido.id(), pedido.ano()).orElseThrow(() -> new RecursoNaoEncontradoException("órgão", pedido.id()));
    }
}
