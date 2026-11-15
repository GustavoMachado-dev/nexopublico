package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.OrgaosRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para órgãos: um método por endpoint de OrgaosRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class LegislativeBodiesClient {

    private final ChamberHttpClient http;

    public LegislativeBodiesClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /orgaos */
    public OrgaosRaw.Listar.ServerResponseRaw listar(OrgaosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id} */
    public OrgaosRaw.BuscarPorId.ServerResponseRaw buscarPorId(OrgaosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id}/eventos */
    public OrgaosRaw.Eventos.ServerResponseRaw eventos(OrgaosRaw.Eventos.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.Eventos.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id}/membros */
    public OrgaosRaw.Membros.ServerResponseRaw membros(OrgaosRaw.Membros.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.Membros.ServerResponseRaw.class);
    }

    /** GET /orgaos/{id}/votacoes */
    public OrgaosRaw.Votacoes.ServerResponseRaw votacoes(OrgaosRaw.Votacoes.ClientRequestRaw request) {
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
    public OrgaosRaw.SituacoesOrgao.ServerResponseRaw situacoesOrgao(OrgaosRaw.SituacoesOrgao.ClientRequestRaw request) {
        return http.get(request, OrgaosRaw.SituacoesOrgao.ServerResponseRaw.class);
    }

    /** GET /referencias/situacoesOrgao */
    public OrgaosRaw.SituacoesOrgao.ServerResponseRaw situacoesOrgao() {
        return situacoesOrgao(new OrgaosRaw.SituacoesOrgao.ClientRequestRaw());
    }
}
