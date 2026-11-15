package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.OpenReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.DeleteReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.ListReportsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.reports.SaveReportUsecase;
import br.dev.gfmachado.nexopublico.core.model.Report;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Relatórios com IA salvos na conta (docs/spec-contas-ia-infra.md, C4). */
@Service
@Transactional(timeout = 10)
public class ReportsService {

    private final SaveReportUsecase save;
    private final ListReportsUsecase list;
    private final OpenReportUsecase open;
    private final DeleteReportUsecase remove;

    public ReportsService(SaveReportUsecase save, ListReportsUsecase list, OpenReportUsecase open,
                             DeleteReportUsecase remove) {
        this.save = save;
        this.list = list;
        this.open = open;
        this.remove = remove;
    }

    public long save(SaveReportUsecase.Input p) { return save.execute(p); }

    @Transactional(readOnly = true, timeout = 10)
    public List<Report.Summary> list(long userId) { return list.execute(userId); }

    @Transactional(readOnly = true, timeout = 10)
    public Report open(OpenReportUsecase.Input p) { return open.execute(p); }

    public void remove(DeleteReportUsecase.Input p) { remove.execute(p); }
}
