package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.ConsultarVisitasUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RegistrarVisitaUsecase;
import br.dev.gfmachado.nexopublico.core.model.Visitas;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

/** Contagem de visitas: registro pelo servidor do site e leitura das contagens. */
@Service
public class VisitasService {

    private final RegistrarVisitaUsecase registrar;
    private final ConsultarVisitasUsecase consultar;

    public VisitasService(RegistrarVisitaUsecase registrar, ConsultarVisitasUsecase consultar) {
        this.registrar = registrar;
        this.consultar = consultar;
    }

    @Transactional(timeout = 5)
    public RegistrarVisitaUsecase.Situacao registrar(LocalDate dia, String ip, String userAgent) {
        return registrar.executar(new RegistrarVisitaUsecase.Pedido(dia, ip, userAgent));
    }

    @Transactional(readOnly = true, timeout = 5)
    public Visitas consultar(LocalDate hoje) {
        return consultar.executar(hoje);
    }
}
