package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.OpenReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.DeleteReportUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.ListReportsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios.SaveReportUsecase;
import br.dev.gfmachado.nexopublico.core.model.Report;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Relatórios com IA salvos na conta (docs/spec-contas-ia-infra.md, C4). */
@Service
@Transactional(timeout = 10)
public class ReportsService {

    private final SaveReportUsecase salvar;
    private final ListReportsUsecase listar;
    private final OpenReportUsecase abrir;
    private final DeleteReportUsecase excluir;

    public ReportsService(SaveReportUsecase salvar, ListReportsUsecase listar, OpenReportUsecase abrir,
                             DeleteReportUsecase excluir) {
        this.salvar = salvar;
        this.listar = listar;
        this.abrir = abrir;
        this.excluir = excluir;
    }

    public long salvar(SaveReportUsecase.Input p) { return salvar.executar(p); }

    @Transactional(readOnly = true, timeout = 10)
    public List<Report.Summary> listar(long usuarioId) { return listar.executar(usuarioId); }

    @Transactional(readOnly = true, timeout = 10)
    public Report abrir(OpenReportUsecase.Input p) { return abrir.executar(p); }

    public void excluir(DeleteReportUsecase.Input p) { excluir.executar(p); }
}
