package br.dev.gfmachado.nexopublico.application.usecases.cases.frentes;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.consulta.FrentesConsulta;
import br.dev.gfmachado.nexopublico.core.port.consulta.ConsultaFrentesPorta;
import org.springframework.stereotype.Component;

/** Detalhe da frente parlamentar com membros e composição por partido. */
@Component
public class BuscarFrenteUsecase implements Usecase<BuscarFrenteUsecase.Pedido, FrentesConsulta.Detalhe> {

    public record Pedido(int id) {}

    private final ConsultaFrentesPorta porta;

    public BuscarFrenteUsecase(ConsultaFrentesPorta porta) {
        this.porta = porta;
    }

    @Override
    public FrentesConsulta.Detalhe executar(Pedido pedido) {
        return porta.detalhe(pedido.id()).orElseThrow(() -> new RecursoNaoEncontradoException("frente", pedido.id()));
    }
}
