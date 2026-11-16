package br.dev.gfmachado.nexopublico.presentation.api;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

/**
 * Manual sending of the e-mail alerts (C2), with the same rule as the automatic sending after the daily data load:
 * accounts already checked today are not sent again. Used to verify the first sending in production and locally.
 * Protected like the other /admin routes; only exists when accounts are enabled.
 */
@Hidden
@RequestMapping("/admin/alertas")
public interface AdminAlertsApi {

    /** Summary: accounts checked, e-mails sent and not sent (daily cap or service failure). */
    @PostMapping
    Map<String, Integer> send();
}
