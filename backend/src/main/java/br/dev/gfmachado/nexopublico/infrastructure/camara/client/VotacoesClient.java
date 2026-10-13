package br.dev.gfmachado.nexopublico.infrastructure.camara.client;

import br.dev.gfmachado.nexopublico.infrastructure.camara.CamaraHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.VotacoesRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para votações: um método por endpoint de VotacoesRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class VotacoesClient {

    private final CamaraHttpClient http;

    public VotacoesClient(CamaraHttpClient http) {
        this.http = http;
    }

    /** GET /votacoes */
    public VotacoesRaw.Listar.ServerResponseRaw listar(VotacoesRaw.Listar.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /votacoes/{id} */
    public VotacoesRaw.BuscarPorId.ServerResponseRaw buscarPorId(VotacoesRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /votacoes/{id}/orientacoes */
    public VotacoesRaw.Orientacoes.ServerResponseRaw orientacoes(VotacoesRaw.Orientacoes.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.Orientacoes.ServerResponseRaw.class);
    }

    /** GET /votacoes/{id}/votos */
    public VotacoesRaw.Votos.ServerResponseRaw votos(VotacoesRaw.Votos.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.Votos.ServerResponseRaw.class);
    }
}
