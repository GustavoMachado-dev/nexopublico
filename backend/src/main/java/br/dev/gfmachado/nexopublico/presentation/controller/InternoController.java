package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.VisitasService;
import br.dev.gfmachado.nexopublico.presentation.api.InternoApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InternoController implements InternoApi {

    private final VisitasService visitas;

    public InternoController(VisitasService visitas) {
        this.visitas = visitas;
    }

    @Override
    public ResponseEntity<Void> registrarVisita(Visita visita) {
        visitas.registrar(Datas.hoje(), visita.ip(), visita.userAgent());
        return ResponseEntity.noContent().build();
    }
}
