package br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.conta.ReportPort;
import org.springframework.stereotype.Component;

/** Exclui um relatório salvo da própria conta; 404 se não existe ou é de outra conta. */
@Component
public class DeleteReportUsecase implements Usecase<DeleteReportUsecase.Input, Void> {

    public record Input(long usuarioId, long id) {}

    private final ReportPort relatorios;

    public DeleteReportUsecase(ReportPort relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public Void executar(Input p) {
        if (!relatorios.excluir(p.usuarioId(), p.id())) throw new ResourceNotFoundException("relatório", p.id());
        return null;
    }
}
