package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.LegislaturasRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for legislative terms: one method per LegislaturasRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class LegislativeTermsClient {

    private final ChamberHttpClient http;

    public LegislativeTermsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /legislaturas */
    public LegislaturasRaw.Listar.ServerResponseRaw list(LegislaturasRaw.Listar.ClientRequestRaw request) {
        return http.get(request, LegislaturasRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /legislaturas/{id} */
    public LegislaturasRaw.BuscarPorId.ServerResponseRaw findById(LegislaturasRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, LegislaturasRaw.BuscarPorId.ServerResponseRaw.class);
    }
}
