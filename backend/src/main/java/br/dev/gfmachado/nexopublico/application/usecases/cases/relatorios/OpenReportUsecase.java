package br.dev.gfmachado.nexopublico.application.usecases.cases.relatorios;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.Report;
import br.dev.gfmachado.nexopublico.core.port.conta.ReportPort;
import org.springframework.stereotype.Component;

/** Um relatório salvo; 404 se não existe ou é de outra conta (as duas situações respondem igual). */
@Component
public class OpenReportUsecase implements Usecase<OpenReportUsecase.Input, Report> {

    public record Input(long usuarioId, long id) {}

    private final ReportPort relatorios;

    public OpenReportUsecase(ReportPort relatorios) {
        this.relatorios = relatorios;
    }

    @Override
    public Report executar(Input p) {
        return relatorios.buscar(p.usuarioId(), p.id()).orElseThrow(() -> new ResourceNotFoundException("relatório", p.id()));
    }
}
