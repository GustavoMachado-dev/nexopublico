package br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.Relatorio;
import br.dev.gfmachado.nexopublico.core.port.conta.RelatorioPorta;
import org.springframework.stereotype.Component;

/** Um relatório salvo; 404 se não existe ou é de outra conta (as duas situações respondem igual). */
@Component
public class AbrirRelatorioUsecase implements Usecase<AbrirRelatorioUsecase.Pedido, Relatorio> {

    public record Pedido(long usuarioId, long id) {}

    private final RelatorioPorta relatorios;

    public AbrirRelatorioUsecase(RelatorioPorta relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public Relatorio executar(Pedido p) {
        return relatorios.buscar(p.usuarioId(), p.id()).orElseThrow(() -> new RecursoNaoEncontradoException("relatório", p.id()));
    }
}
