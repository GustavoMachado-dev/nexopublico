package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.PartidosRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for parties: one method per PartidosRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class PartiesClient {

    private final ChamberHttpClient http;

    public PartiesClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /partidos */
    public PartidosRaw.Listar.ServerResponseRaw list(PartidosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, PartidosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /partidos/{id} */
    public PartidosRaw.BuscarPorId.ServerResponseRaw findById(PartidosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, PartidosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /partidos/{id}/membros */
    public PartidosRaw.Membros.ServerResponseRaw members(PartidosRaw.Membros.ClientRequestRaw request) {
        return http.get(request, PartidosRaw.Membros.ServerResponseRaw.class);
    }
}
