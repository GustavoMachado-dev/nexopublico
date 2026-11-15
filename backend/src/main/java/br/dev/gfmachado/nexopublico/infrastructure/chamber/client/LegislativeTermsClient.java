package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.LegislaturasRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para legislaturas: um método por endpoint de LegislaturasRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class LegislativeTermsClient {

    private final ChamberHttpClient http;

    public LegislativeTermsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /legislaturas */
    public LegislaturasRaw.Listar.ServerResponseRaw listar(LegislaturasRaw.Listar.ClientRequestRaw request) {
        return http.get(request, LegislaturasRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /legislaturas/{id} */
    public LegislaturasRaw.BuscarPorId.ServerResponseRaw buscarPorId(LegislaturasRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, LegislaturasRaw.BuscarPorId.ServerResponseRaw.class);
    }
}
