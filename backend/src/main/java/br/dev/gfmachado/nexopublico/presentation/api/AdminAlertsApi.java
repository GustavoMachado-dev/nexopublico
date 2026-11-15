package br.dev.gfmachado.nexopublico.presentation.api;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.Map;

/**
 * Envio manual dos alertas por e-mail (C2), com a mesma regra do envio automático depois da carga diária: quem já
 * foi verificado hoje não recebe de novo. Para conferir o primeiro envio em produção e na execução local.
 * Protegido como as demais rotas /admin; só existe com as contas ligadas.
 */
@Hidden
@RequestMapping("/admin/alertas")
public interface AdminAlertsApi {

    /** Summary: contas verificadas, e-mails enviados e não enviados (teto do dia ou falha do serviço). */
    @PostMapping
    Map<String, Integer> enviar();
}
