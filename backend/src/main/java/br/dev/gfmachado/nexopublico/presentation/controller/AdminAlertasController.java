package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AlertasService;
import br.dev.gfmachado.nexopublico.presentation.api.AdminAlertasApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.Datas;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class AdminAlertasController implements AdminAlertasApi {

    private final AlertasService alertas;

    public AdminAlertasController(AlertasService alertas) {
        this.alertas = alertas;
    }

    @Override
    public Map<String, Integer> enviar() {
        var r = alertas.enviar(Datas.hoje());
        return Map.of("verificadas", r.verificadas(), "enviados", r.enviados(), "naoEnviados", r.naoEnviados());
    }
}
