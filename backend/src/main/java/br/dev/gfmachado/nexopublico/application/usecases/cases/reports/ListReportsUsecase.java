package br.dev.gfmachado.nexopublico.application.usecases.cases.reports;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.port.account.ReportPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Saved reports of the account, from newest to oldest, without the text. */
@Component
public class ListReportsUsecase implements Usecase<Long, List<Report.Summary>> {

    private final ReportPort reports;

    public ListReportsUsecase(ReportPort reports) {
        this.reports = reports;
    }

    @Override
    public List<Report.Summary> execute(Long userId) {
        return reports.list(userId);
    }
}
