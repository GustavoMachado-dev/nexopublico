package br.dev.gfmachado.nexopublico.infrastructure.camara.client;

import br.dev.gfmachado.nexopublico.infrastructure.camara.CamaraHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.FrentesRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para frentes parlamentares: um método por endpoint de FrentesRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class FrentesClient {

    private final CamaraHttpClient http;

    public FrentesClient(CamaraHttpClient http) {
        this.http = http;
    }

    /** GET /frentes */
    public FrentesRaw.Listar.ServerResponseRaw listar(FrentesRaw.Listar.ClientRequestRaw request) {
        return http.get(request, FrentesRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /frentes/{id} */
    public FrentesRaw.BuscarPorId.ServerResponseRaw buscarPorId(FrentesRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, FrentesRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /frentes/{id}/membros */
    public FrentesRaw.Membros.ServerResponseRaw membros(FrentesRaw.Membros.ClientRequestRaw request) {
        return http.get(request, FrentesRaw.Membros.ServerResponseRaw.class);
    }
}
