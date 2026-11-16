package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.FrentesRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for parliamentary fronts: one method per FrentesRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class ParliamentaryFrontsClient {

    private final ChamberHttpClient http;

    public ParliamentaryFrontsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /frentes */
    public FrentesRaw.Listar.ServerResponseRaw list(FrentesRaw.Listar.ClientRequestRaw request) {
        return http.get(request, FrentesRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /frentes/{id} */
    public FrentesRaw.BuscarPorId.ServerResponseRaw findById(FrentesRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, FrentesRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /frentes/{id}/membros */
    public FrentesRaw.Membros.ServerResponseRaw members(FrentesRaw.Membros.ClientRequestRaw request) {
        return http.get(request, FrentesRaw.Membros.ServerResponseRaw.class);
    }
}
