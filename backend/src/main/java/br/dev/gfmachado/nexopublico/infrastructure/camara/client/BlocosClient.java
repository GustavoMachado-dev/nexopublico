package br.dev.gfmachado.nexopublico.infrastructure.camara.client;

import br.dev.gfmachado.nexopublico.infrastructure.camara.CamaraHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.BlocosRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para blocos parlamentares: um método por endpoint de BlocosRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class BlocosClient {

    private final CamaraHttpClient http;

    public BlocosClient(CamaraHttpClient http) {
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
