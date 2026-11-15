package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para proposições: um método por endpoint de ProposicoesRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class LegislativeProposalsClient {

    private final ChamberHttpClient http;

    public LegislativeProposalsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /proposicoes */
    public ProposicoesRaw.Listar.ServerResponseRaw listar(ProposicoesRaw.Listar.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id} */
    public ProposicoesRaw.BuscarPorId.ServerResponseRaw buscarPorId(ProposicoesRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/autores */
    public ProposicoesRaw.Autores.ServerResponseRaw autores(ProposicoesRaw.Autores.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Autores.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/relacionadas */
    public ProposicoesRaw.Relacionadas.ServerResponseRaw relacionadas(ProposicoesRaw.Relacionadas.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Relacionadas.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/temas */
    public ProposicoesRaw.Temas.ServerResponseRaw temas(ProposicoesRaw.Temas.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Temas.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/tramitacoes */
    public ProposicoesRaw.Tramitacoes.ServerResponseRaw tramitacoes(ProposicoesRaw.Tramitacoes.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Tramitacoes.ServerResponseRaw.class);
    }

    /** GET /proposicoes/{id}/votacoes */
    public ProposicoesRaw.Votacoes.ServerResponseRaw votacoes(ProposicoesRaw.Votacoes.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.Votacoes.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codSituacao */
    public ProposicoesRaw.CodSituacao.ServerResponseRaw codSituacao(ProposicoesRaw.CodSituacao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodSituacao.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codSituacao */
    public ProposicoesRaw.CodSituacao.ServerResponseRaw codSituacao() {
        return codSituacao(new ProposicoesRaw.CodSituacao.ClientRequestRaw());
    }

    /** GET /referencias/situacoesProposicao */
    public ProposicoesRaw.SituacoesProposicao.ServerResponseRaw situacoesProposicao(ProposicoesRaw.SituacoesProposicao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.SituacoesProposicao.ServerResponseRaw.class);
    }

    /** GET /referencias/situacoesProposicao */
    public ProposicoesRaw.SituacoesProposicao.ServerResponseRaw situacoesProposicao() {
        return situacoesProposicao(new ProposicoesRaw.SituacoesProposicao.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/codTema */
    public ProposicoesRaw.CodTema.ServerResponseRaw codTema(ProposicoesRaw.CodTema.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodTema.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codTema */
    public ProposicoesRaw.CodTema.ServerResponseRaw codTema() {
        return codTema(new ProposicoesRaw.CodTema.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/codTipoAutor */
    public ProposicoesRaw.CodTipoAutor.ServerResponseRaw codTipoAutor(ProposicoesRaw.CodTipoAutor.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodTipoAutor.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codTipoAutor */
    public ProposicoesRaw.CodTipoAutor.ServerResponseRaw codTipoAutor() {
        return codTipoAutor(new ProposicoesRaw.CodTipoAutor.ClientRequestRaw());
    }

    /** GET /referencias/tiposAutor */
    public ProposicoesRaw.TiposAutor.ServerResponseRaw tiposAutor(ProposicoesRaw.TiposAutor.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.TiposAutor.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposAutor */
    public ProposicoesRaw.TiposAutor.ServerResponseRaw tiposAutor() {
        return tiposAutor(new ProposicoesRaw.TiposAutor.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/codTipoTramitacao */
    public ProposicoesRaw.CodTipoTramitacao.ServerResponseRaw codTipoTramitacao(ProposicoesRaw.CodTipoTramitacao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.CodTipoTramitacao.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/codTipoTramitacao */
    public ProposicoesRaw.CodTipoTramitacao.ServerResponseRaw codTipoTramitacao() {
        return codTipoTramitacao(new ProposicoesRaw.CodTipoTramitacao.ClientRequestRaw());
    }

    /** GET /referencias/tiposTramitacao */
    public ProposicoesRaw.TiposTramitacao.ServerResponseRaw tiposTramitacao(ProposicoesRaw.TiposTramitacao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.TiposTramitacao.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposTramitacao */
    public ProposicoesRaw.TiposTramitacao.ServerResponseRaw tiposTramitacao() {
        return tiposTramitacao(new ProposicoesRaw.TiposTramitacao.ClientRequestRaw());
    }

    /** GET /referencias/proposicoes/siglaTipo */
    public ProposicoesRaw.SiglaTipo.ServerResponseRaw siglaTipo(ProposicoesRaw.SiglaTipo.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.SiglaTipo.ServerResponseRaw.class);
    }

    /** GET /referencias/proposicoes/siglaTipo */
    public ProposicoesRaw.SiglaTipo.ServerResponseRaw siglaTipo() {
        return siglaTipo(new ProposicoesRaw.SiglaTipo.ClientRequestRaw());
    }

    /** GET /referencias/tiposProposicao */
    public ProposicoesRaw.TiposProposicao.ServerResponseRaw tiposProposicao(ProposicoesRaw.TiposProposicao.ClientRequestRaw request) {
        return http.get(request, ProposicoesRaw.TiposProposicao.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposProposicao */
    public ProposicoesRaw.TiposProposicao.ServerResponseRaw tiposProposicao() {
        return tiposProposicao(new ProposicoesRaw.TiposProposicao.ClientRequestRaw());
    }
}
