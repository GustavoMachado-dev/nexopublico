package br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.port.conta.RelatorioPorta;
import org.springframework.stereotype.Component;

/** Exclui um relatório salvo da própria conta; 404 se não existe ou é de outra conta. */
@Component
public class ExcluirRelatorioUsecase implements Usecase<ExcluirRelatorioUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, long id) {}

    private final RelatorioPorta relatorios;

    public ExcluirRelatorioUsecase(RelatorioPorta relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public Void executar(Pedido p) {
        if (!relatorios.excluir(p.usuarioId(), p.id())) throw new RecursoNaoEncontradoException("relatório", p.id());
        return null;
    }
}
