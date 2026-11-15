package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.PartidosRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para partidos: um método por endpoint de PartidosRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class PartiesClient {

    private final ChamberHttpClient http;

    public PartiesClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /partidos */
    public PartidosRaw.Listar.ServerResponseRaw listar(PartidosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, PartidosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /partidos/{id} */
    public PartidosRaw.BuscarPorId.ServerResponseRaw buscarPorId(PartidosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, PartidosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /partidos/{id}/membros */
    public PartidosRaw.Membros.ServerResponseRaw membros(PartidosRaw.Membros.ClientRequestRaw request) {
        return http.get(request, PartidosRaw.Membros.ServerResponseRaw.class);
    }
}
