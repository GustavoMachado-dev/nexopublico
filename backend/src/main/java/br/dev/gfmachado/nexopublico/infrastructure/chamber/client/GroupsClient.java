package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.GruposRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para grupos interparlamentares: um método por endpoint de GruposRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class GroupsClient {

    private final ChamberHttpClient http;

    public GroupsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /grupos */
    public GruposRaw.Listar.ServerResponseRaw listar(GruposRaw.Listar.ClientRequestRaw request) {
        return http.get(request, GruposRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /grupos/{id} */
    public GruposRaw.BuscarPorId.ServerResponseRaw buscarPorId(GruposRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, GruposRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /grupos/{id}/historico */
    public GruposRaw.Historico.ServerResponseRaw historico(GruposRaw.Historico.ClientRequestRaw request) {
        return http.get(request, GruposRaw.Historico.ServerResponseRaw.class);
    }

    /** GET /grupos/{id}/membros */
    public GruposRaw.Membros.ServerResponseRaw membros(GruposRaw.Membros.ClientRequestRaw request) {
        return http.get(request, GruposRaw.Membros.ServerResponseRaw.class);
    }
}
