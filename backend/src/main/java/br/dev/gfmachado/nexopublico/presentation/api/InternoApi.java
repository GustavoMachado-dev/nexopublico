package br.dev.gfmachado.nexopublico.presentation.api;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;

/** Chamadas do servidor do site (HTTP Basic, papel INTERNO). Fora da documentação pública. */
@Hidden
@RequestMapping("/interno")
public interface InternoApi {

    /**
     * @param ip        IP do visitante, como o servidor do site recebeu (só entra no hash do dia).
     * @param userAgent User-Agent do navegador (idem).
     */
    record Visita(@Size(max = 64) String ip, @NotBlank @Size(max = 512) String userAgent) {}

    /** Registra uma página vista; 204 sempre, para o site não depender da resposta. */
    @PostMapping("/visitas")
    ResponseEntity<Void> registrarVisita(@Valid @RequestBody Visita visita);
}
