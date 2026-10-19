package br.dev.gfmachado.nexopublico.application.usecases.cases.visitas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Visitas;
import br.dev.gfmachado.nexopublico.core.port.VisitaPorta;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Visitas e páginas vistas de hoje, da semana, do mês e do ano correntes e o total. */
@Component
public class ConsultarVisitasUsecase implements Usecase<LocalDate, Visitas> {

    private final VisitaPorta visitas;

    public ConsultarVisitasUsecase(VisitaPorta visitas) {
        this.visitas = visitas;
    }

    @Override
    public Visitas executar(LocalDate hoje) {
        return visitas.contagens(hoje);
    }
}
