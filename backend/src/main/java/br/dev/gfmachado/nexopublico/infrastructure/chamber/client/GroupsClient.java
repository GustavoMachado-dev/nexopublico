package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.GruposRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for interparliamentary groups: one method per GruposRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class GroupsClient {

    private final ChamberHttpClient http;

    public GroupsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /grupos */
    public GruposRaw.Listar.ServerResponseRaw list(GruposRaw.Listar.ClientRequestRaw request) {
        return http.get(request, GruposRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /grupos/{id} */
    public GruposRaw.BuscarPorId.ServerResponseRaw findById(GruposRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, GruposRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /grupos/{id}/historico */
    public GruposRaw.Historico.ServerResponseRaw history(GruposRaw.Historico.ClientRequestRaw request) {
        return http.get(request, GruposRaw.Historico.ServerResponseRaw.class);
    }

    /** GET /grupos/{id}/membros */
    public GruposRaw.Membros.ServerResponseRaw members(GruposRaw.Membros.ClientRequestRaw request) {
        return http.get(request, GruposRaw.Membros.ServerResponseRaw.class);
    }
}
