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

    private final AlertsService alerts;

    public AdminAlertsController(AlertsService alerts) {
        this.alerts = alerts;
    }

    @Override
    public Map<String, Integer> send() {
        var r = alerts.send(Dates.today());
        return Map.of("verificadas", r.verified(), "enviados", r.sent(), "naoEnviados", r.unsent());
    }
}
