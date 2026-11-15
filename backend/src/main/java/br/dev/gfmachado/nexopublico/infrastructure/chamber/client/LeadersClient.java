package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.LideresRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para líderes: um método por endpoint de LideresRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class LeadersClient {

    private final ChamberHttpClient http;

    public LeadersClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /legislaturas/{id}/lideres */
    public LideresRaw.PorLegislatura.ServerResponseRaw porLegislatura(LideresRaw.PorLegislatura.ClientRequestRaw request) {
        return http.get(request, LideresRaw.PorLegislatura.ServerResponseRaw.class);
    }

    /** GET /partidos/{id}/lideres */
    public LideresRaw.PorPartido.ServerResponseRaw porPartido(LideresRaw.PorPartido.ClientRequestRaw request) {
        return http.get(request, LideresRaw.PorPartido.ServerResponseRaw.class);
    }
}
