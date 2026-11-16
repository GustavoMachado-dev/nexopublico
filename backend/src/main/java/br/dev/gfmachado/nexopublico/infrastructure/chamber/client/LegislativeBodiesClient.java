package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.OrgaosRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for legislative bodies: one method per OrgaosRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class LegislativeBodiesClient {

    private final ChamberHttpClient http;

    public LegislativeBodiesClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /orgaos */
    public OrgaosRaw.Listar.ServerResponseRaw list(OrgaosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id} */
    public OrgaosRaw.BuscarPorId.ServerResponseRaw findById(OrgaosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id}/eventos */
    public OrgaosRaw.Eventos.ServerResponseRaw events(OrgaosRaw.Eventos.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.Eventos.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id}/membros */
    public OrgaosRaw.Membros.ServerResponseRaw members(OrgaosRaw.Membros.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.Membros.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id}/votacoes */
    public OrgaosRaw.Votacoes.ServerResponseRaw votingEvents(OrgaosRaw.Votacoes.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.Votacoes.ServerResponseRaw.class);
    }

    /** GET /referencias/orgaos/codSituacao */
    public OrgaosRaw.CodSituacao.ServerResponseRaw codSituacao(OrgaosRaw.CodSituacao.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.CodSituacao.ServerResponseRaw.class);
    }

    /** GET /referencias/orgaos/codSituacao */
    public OrgaosRaw.CodSituacao.ServerResponseRaw codSituacao() {
        return codSituacao(new OrgaosRaw.CodSituacao.ClientRequestRaw());
    }

    /** GET /referencias/situacoesOrgao */
    public OrgaosRaw.SituacoesOrgao.ServerResponseRaw bodySituations(OrgaosRaw.SituacoesOrgao.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.SituacoesOrgao.ServerResponseRaw.class);
    }

    /** GET /referencias/situacoesOrgao */
    public OrgaosRaw.SituacoesOrgao.ServerResponseRaw bodySituations() {
        return bodySituations(new OrgaosRaw.SituacoesOrgao.ClientRequestRaw());
    }
}
