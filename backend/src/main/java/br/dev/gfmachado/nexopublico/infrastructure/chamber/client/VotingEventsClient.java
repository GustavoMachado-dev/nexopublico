package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.VotacoesRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for voting events: one method per VotacoesRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class VotingEventsClient {

    private final ChamberHttpClient http;

    public VotingEventsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /votacoes */
    public VotacoesRaw.Listar.ServerResponseRaw list(VotacoesRaw.Listar.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /votacoes/{id} */
    public VotacoesRaw.BuscarPorId.ServerResponseRaw findById(VotacoesRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /votacoes/{id}/orientacoes */
    public VotacoesRaw.Orientacoes.ServerResponseRaw guidances(VotacoesRaw.Orientacoes.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.Orientacoes.ServerResponseRaw.class);
    }

    /** GET /votacoes/{id}/votos */
    public VotacoesRaw.Votos.ServerResponseRaw votes(VotacoesRaw.Votos.ClientRequestRaw request) {
        return http.get(request, VotacoesRaw.Votos.ServerResponseRaw.class);
    }
}
