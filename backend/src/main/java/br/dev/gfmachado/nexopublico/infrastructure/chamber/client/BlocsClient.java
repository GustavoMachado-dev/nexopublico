package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.BlocosRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para blocos parlamentares: um método por endpoint de BlocosRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class BlocsClient {

    private final ChamberHttpClient http;

    public BlocsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /blocos */
    public BlocosRaw.Listar.ServerResponseRaw listar(BlocosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, BlocosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /blocos/{id} */
    public BlocosRaw.BuscarPorId.ServerResponseRaw buscarPorId(BlocosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, BlocosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /blocos/{id}/partidos */
    public BlocosRaw.Partidos.ServerResponseRaw partidos(BlocosRaw.Partidos.ClientRequestRaw request) {
        return http.get(request, BlocosRaw.Partidos.ServerResponseRaw.class);
    }
}
