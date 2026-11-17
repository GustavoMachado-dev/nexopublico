package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for legislative proposals: one method per ProposicoesRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class LegislativeProposalsClient {

    private final ChamberHttpClient http;

    public LegislativeProposalsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /proposicoes */
    public ProposicoesRaw.Listar.ServerResponseRaw list(ProposicoesRaw.Listar.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id} */
    public ProposicoesRaw.BuscarPorId.ServerResponseRaw findById(ProposicoesRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/autores */
    public ProposicoesRaw.Autores.ServerResponseRaw authors(ProposicoesRaw.Autores.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Autores.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/relacionadas */
    public ProposicoesRaw.Relacionadas.ServerResponseRaw related(ProposicoesRaw.Relacionadas.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Relacionadas.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/temas */
    public ProposicoesRaw.Temas.ServerResponseRaw themes(ProposicoesRaw.Temas.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Temas.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/tramitacoes */
    public ProposicoesRaw.Tramitacoes.ServerResponseRaw proceedings(ProposicoesRaw.Tramitacoes.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Tramitacoes.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/votacoes */
    public ProposicoesRaw.Votacoes.ServerResponseRaw votingEvents(ProposicoesRaw.Votacoes.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Votacoes.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codSituacao */
    public ProposicoesRaw.CodSituacao.ServerResponseRaw situationCode(ProposicoesRaw.CodSituacao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodSituacao.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codSituacao */
    public ProposicoesRaw.CodSituacao.ServerResponseRaw situationCode() {
        return situationCode(new ProposicoesRaw.CodSituacao.ClientRequestRaw());
    }

    /** GET /referencias/situacoesProposicao */
    public ProposicoesRaw.SituacoesProposicao.ServerResponseRaw proposalSituations(ProposicoesRaw.SituacoesProposicao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.SituacoesProposicao.ServerResponseRaw.class);
    }

    /** GET /referencias/situacoesProposicao */
    public ProposicoesRaw.SituacoesProposicao.ServerResponseRaw proposalSituations() {
        return proposalSituations(new ProposicoesRaw.SituacoesProposicao.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/codTema */
    public ProposicoesRaw.CodTema.ServerResponseRaw themeCode(ProposicoesRaw.CodTema.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodTema.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codTema */
    public ProposicoesRaw.CodTema.ServerResponseRaw themeCode() {
        return themeCode(new ProposicoesRaw.CodTema.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/codTipoAutor */
    public ProposicoesRaw.CodTipoAutor.ServerResponseRaw authorKindCode(ProposicoesRaw.CodTipoAutor.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodTipoAutor.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codTipoAutor */
    public ProposicoesRaw.CodTipoAutor.ServerResponseRaw authorKindCode() {
        return authorKindCode(new ProposicoesRaw.CodTipoAutor.ClientRequestRaw());
    }

    /** GET /referencias/tiposAutor */
    public ProposicoesRaw.TiposAutor.ServerResponseRaw authorKinds(ProposicoesRaw.TiposAutor.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.TiposAutor.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposAutor */
    public ProposicoesRaw.TiposAutor.ServerResponseRaw authorKinds() {
        return authorKinds(new ProposicoesRaw.TiposAutor.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/codTipoTramitacao */
    public ProposicoesRaw.CodTipoTramitacao.ServerResponseRaw proceedingKindCode(ProposicoesRaw.CodTipoTramitacao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodTipoTramitacao.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codTipoTramitacao */
    public ProposicoesRaw.CodTipoTramitacao.ServerResponseRaw proceedingKindCode() {
        return proceedingKindCode(new ProposicoesRaw.CodTipoTramitacao.ClientRequestRaw());
    }

    /** GET /referencias/tiposTramitacao */
    public ProposicoesRaw.TiposTramitacao.ServerResponseRaw proceedingKinds(ProposicoesRaw.TiposTramitacao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.TiposTramitacao.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposTramitacao */
    public ProposicoesRaw.TiposTramitacao.ServerResponseRaw proceedingKinds() {
        return proceedingKinds(new ProposicoesRaw.TiposTramitacao.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/siglaTipo */
    public ProposicoesRaw.SiglaTipo.ServerResponseRaw kindAcronym(ProposicoesRaw.SiglaTipo.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.SiglaTipo.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/siglaTipo */
    public ProposicoesRaw.SiglaTipo.ServerResponseRaw kindAcronym() {
        return kindAcronym(new ProposicoesRaw.SiglaTipo.ClientRequestRaw());
    }

    /** GET /referencias/tiposProposicao */
    public ProposicoesRaw.TiposProposicao.ServerResponseRaw proposalKinds(ProposicoesRaw.TiposProposicao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.TiposProposicao.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposProposicao */
    public ProposicoesRaw.TiposProposicao.ServerResponseRaw proposalKinds() {
        return proposalKinds(new ProposicoesRaw.TiposProposicao.ClientRequestRaw());
    }
}
