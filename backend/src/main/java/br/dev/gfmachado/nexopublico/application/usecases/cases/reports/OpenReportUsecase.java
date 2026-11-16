package br.dev.gfmachado.nexopublico.application.usecases.cases.reports;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.port.account.ReportPort;
import org.springframework.stereotype.Component;

/** A saved report; 404 if it does not exist or belongs to another account (both cases respond the same way). */
@Component
public class OpenReportUsecase implements Usecase<OpenReportUsecase.Input, Report> {

    public record Input(long userId, long id) {}

    private final ReportPort reports;

    public OpenReportUsecase(ReportPort reports) {
        this.reports = reports;
    }

    @Override
    public Report execute(Input p) {
        return reports.find(p.userId(), p.id()).orElseThrow(() -> new ResourceNotFoundException("relatório", p.id()));
    }
}
