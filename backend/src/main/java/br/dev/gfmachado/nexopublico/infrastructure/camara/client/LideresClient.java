package br.dev.gfmachado.nexopublico.infrastructure.camara.client;

import br.dev.gfmachado.nexopublico.infrastructure.camara.CamaraHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.LideresRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para líderes: um método por endpoint de LideresRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class LideresClient {

    private final CamaraHttpClient http;

    public LideresClient(CamaraHttpClient http) {
        this.http = http;
    }

    /** GET /legislaturas/{id}/lideres */
    public LideresRaw.PorLegislatura.ServerResponseRaw porLegislatura(LideresRaw.PorLegislatura.ClientRequestRaw request) {
        return http.get(request, LideresRaw.PorLegislatura.ServerResponseRaw.class);
    }

    /** GET /partidos/{id}/lideres */
    public LideresRaw.PorPartido.ServerResponseRaw porPartido(LideresRaw.PorPartido.ClientRequestRaw request) {
        return http.get(request, LideresRaw.PorPartido.ServerResponseRaw.class);
    }
}
