package br.dev.gfmachado.nexopublico.application.usecases.cases.reports;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.ReportPort;
import org.springframework.stereotype.Component;

/** Deletes a saved report of the user's own account; 404 if it does not exist or belongs to another account. */
@Component
public class DeleteReportUsecase implements Usecase<DeleteReportUsecase.Input, Void> {

    public record Input(long userId, long id) {}

    private final ReportPort reports;

    public DeleteReportUsecase(ReportPort reports) {
        this.reports = reports;
    }

    @Override
    public Void execute(Input p) {
        if (!reports.remove(p.userId(), p.id())) throw new ResourceNotFoundException("relatório", p.id());
        return null;
    }
}
