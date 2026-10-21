package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.VisitasService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RegistrarAcessoArquivoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RegistrarVisitaUsecase;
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
        visitas.registrar(new RegistrarVisitaUsecase.Pedido(Datas.hoje(), visita.ip(), visita.userAgent(), visita.referer(),
                visita.tipo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> registrarAcesso(Acesso acesso) {
        visitas.registrarAcesso(new RegistrarAcessoArquivoUsecase.Pedido(Datas.hoje(), acesso.tipo(), acesso.detalhe(),
                acesso.userAgent()));
        return ResponseEntity.noContent().build();
    }
}
