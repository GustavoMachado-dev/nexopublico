package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Visits;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Visits e páginas vistas de hoje, da semana, do mês e do ano correntes e o total. */
@Component
public class QueryVisitsUsecase implements Usecase<LocalDate, Visits> {

    private final VisitPort visitas;

    public QueryVisitsUsecase(VisitPort visitas) {
        this.visitas = visitas;
    }

    @Override
    public Visits executar(LocalDate hoje) {
        return visitas.contagens(hoje);
    }
}
