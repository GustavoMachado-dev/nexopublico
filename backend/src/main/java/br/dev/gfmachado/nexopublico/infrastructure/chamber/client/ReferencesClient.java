package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ReferenciasRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para referências: um método por endpoint de ReferenciasRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class ReferencesClient {

    private final ChamberHttpClient http;

    public ReferencesClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /referencias/deputados */
    public ReferenciasRaw.Deputados.ServerResponseRaw deputies(ReferenciasRaw.Deputados.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.Deputados.ServerResponseRaw.class);
    }

    /** GET /referencias/deputados */
    public ReferenciasRaw.Deputados.ServerResponseRaw deputies() {
        return deputies(new ReferenciasRaw.Deputados.ClientRequestRaw());
    }

    /** GET /referencias/eventos */
    public ReferenciasRaw.Eventos.ServerResponseRaw events(ReferenciasRaw.Eventos.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.Eventos.ServerResponseRaw.class);
    }

    /** GET /referencias/eventos */
    public ReferenciasRaw.Eventos.ServerResponseRaw events() {
        return events(new ReferenciasRaw.Eventos.ClientRequestRaw());
    }

    /** GET /referencias/orgaos */
    public ReferenciasRaw.Orgaos.ServerResponseRaw bodies(ReferenciasRaw.Orgaos.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.Orgaos.ServerResponseRaw.class);
    }

    /** GET /referencias/orgaos */
    public ReferenciasRaw.Orgaos.ServerResponseRaw bodies() {
        return bodies(new ReferenciasRaw.Orgaos.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes */
    public ReferenciasRaw.Proposicoes.ServerResponseRaw proposals(ReferenciasRaw.Proposicoes.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.Proposicoes.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes */
    public ReferenciasRaw.Proposicoes.ServerResponseRaw proposals() {
        return proposals(new ReferenciasRaw.Proposicoes.ClientRequestRaw());
    }

    /** GET /referencias/deputados/codTipoProfissao */
    public ReferenciasRaw.CodTipoProfissao.ServerResponseRaw codTipoProfissao(ReferenciasRaw.CodTipoProfissao.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.CodTipoProfissao.ServerResponseRaw.class);
    }

    /** GET /referencias/deputados/codTipoProfissao */
    public ReferenciasRaw.CodTipoProfissao.ServerResponseRaw codTipoProfissao() {
        return codTipoProfissao(new ReferenciasRaw.CodTipoProfissao.ClientRequestRaw());
    }

    /** GET /referencias/deputados/siglaUF */
    public ReferenciasRaw.SiglaUF.ServerResponseRaw siglaUF(ReferenciasRaw.SiglaUF.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.SiglaUF.ServerResponseRaw.class);
    }

    /** GET /referencias/deputados/siglaUF */
    public ReferenciasRaw.SiglaUF.ServerResponseRaw siglaUF() {
        return siglaUF(new ReferenciasRaw.SiglaUF.ClientRequestRaw());
    }

    /** GET /referencias/uf */
    public ReferenciasRaw.Uf.ServerResponseRaw stateCode(ReferenciasRaw.Uf.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.Uf.ServerResponseRaw.class);
    }

    /** GET /referencias/uf */
    public ReferenciasRaw.Uf.ServerResponseRaw stateCode() {
        return stateCode(new ReferenciasRaw.Uf.ClientRequestRaw());
    }

    /** GET /referencias/deputados/tipoDespesa */
    public ReferenciasRaw.TipoDespesa.ServerResponseRaw expenseKind(ReferenciasRaw.TipoDespesa.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.TipoDespesa.ServerResponseRaw.class);
    }

    /** GET /referencias/deputados/tipoDespesa */
    public ReferenciasRaw.TipoDespesa.ServerResponseRaw expenseKind() {
        return expenseKind(new ReferenciasRaw.TipoDespesa.ClientRequestRaw());
    }

    /** GET /referencias/orgaos/codTipoOrgao */
    public ReferenciasRaw.CodTipoOrgao.ServerResponseRaw codTipoOrgao(ReferenciasRaw.CodTipoOrgao.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.CodTipoOrgao.ServerResponseRaw.class);
    }

    /** GET /referencias/orgaos/codTipoOrgao */
    public ReferenciasRaw.CodTipoOrgao.ServerResponseRaw codTipoOrgao() {
        return codTipoOrgao(new ReferenciasRaw.CodTipoOrgao.ClientRequestRaw());
    }

    /** GET /referencias/tiposOrgao */
    public ReferenciasRaw.TiposOrgao.ServerResponseRaw bodyKinds(ReferenciasRaw.TiposOrgao.ClientRequestRaw request) {
        return http.get(request, ReferenciasRaw.TiposOrgao.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposOrgao */
    public ReferenciasRaw.TiposOrgao.ServerResponseRaw bodyKinds() {
        return bodyKinds(new ReferenciasRaw.TiposOrgao.ClientRequestRaw());
    }
}
