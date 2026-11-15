package br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.port.conta.ReportPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Relatórios salvos da conta, do mais recente para o mais antigo, sem o texto. */
@Component
public class ListReportsUsecase implements Usecase<Long, List<Report.Summary>> {

    private final ReportPort relatorios;

    public ListReportsUsecase(ReportPort relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public List<Report.Summary> executar(Long usuarioId) {
        return relatorios.listar(usuarioId);
    }
}
