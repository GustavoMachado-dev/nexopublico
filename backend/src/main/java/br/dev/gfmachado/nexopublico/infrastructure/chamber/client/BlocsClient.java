package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.BlocosRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for parliamentary blocs: one method per BlocosRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class BlocsClient {

    private final ChamberHttpClient http;

    public BlocsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /blocos */
    public BlocosRaw.Listar.ServerResponseRaw list(BlocosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, BlocosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /blocos/{id} */
    public BlocosRaw.BuscarPorId.ServerResponseRaw findById(BlocosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, BlocosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /blocos/{id}/partidos */
    public BlocosRaw.Partidos.ServerResponseRaw parties(BlocosRaw.Partidos.ClientRequestRaw request) {
        return http.get(request, BlocosRaw.Partidos.ServerResponseRaw.class);
    }
}
