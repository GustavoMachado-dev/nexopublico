package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.LideresRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for leaders: one method per LideresRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class LeadersClient {

    private final ChamberHttpClient http;

    public LeadersClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /legislaturas/{id}/lideres */
    public LideresRaw.PorLegislatura.ServerResponseRaw byTerm(LideresRaw.PorLegislatura.ClientRequestRaw request) {
        return http.get(request, LideresRaw.PorLegislatura.ServerResponseRaw.class);
    }

    /** GET /partidos/{id}/lideres */
    public LideresRaw.PorPartido.ServerResponseRaw byParty(LideresRaw.PorPartido.ClientRequestRaw request) {
        return http.get(request, LideresRaw.PorPartido.ServerResponseRaw.class);
    }
}
