package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AlertsService;
import br.dev.gfmachado.nexopublico.presentation.api.AdminAlertsApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@ConditionalOnProperty(name = "nexopublico.contas.habilitado", havingValue = "true")
public class AdminAlertsController implements AdminAlertsApi {

    private final AlertsService alertas;

    public AdminAlertsController(AlertsService alertas) {
        this.alertas = alertas;
    }

    @Override
    public Map<String, Integer> enviar() {
        var r = alertas.enviar(Dates.hoje());
        return Map.of("verificadas", r.verificadas(), "enviados", r.enviados(), "naoEnviados", r.naoEnviados());
    }
}
