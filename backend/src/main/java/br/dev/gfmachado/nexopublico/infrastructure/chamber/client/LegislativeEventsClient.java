package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw;
import org.springframework.stereotype.Component;

/**
 * Chamber API client for legislative events: one method per EventosRaw endpoint.
 * The parameters of each call are documented in the corresponding ClientRequestRaw.
 */
@Component
public class LegislativeEventsClient {

    private final ChamberHttpClient http;

    public LegislativeEventsClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /eventos */
    public EventosRaw.Listar.ServerResponseRaw list(EventosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /eventos/{id} */
    public EventosRaw.BuscarPorId.ServerResponseRaw findById(EventosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, EventosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /eventos/{id}/deputados */
    public EventosRaw.Deputados.ServerResponseRaw deputies(EventosRaw.Deputados.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Deputados.ServerResponseRaw.class);
    }

    /** GET /eventos/{id}/orgaos */
    public EventosRaw.Orgaos.ServerResponseRaw bodies(EventosRaw.Orgaos.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Orgaos.ServerResponseRaw.class);
    }

    /** GET /eventos/{id}/pauta */
    public EventosRaw.Pauta.ServerResponseRaw agenda(EventosRaw.Pauta.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Pauta.ServerResponseRaw.class);
    }

    /** GET /eventos/{id}/votacoes */
    public EventosRaw.Votacoes.ServerResponseRaw votingEvents(EventosRaw.Votacoes.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Votacoes.ServerResponseRaw.class);
    }

    /** GET /referencias/eventos/codSituacaoEvento */
    public EventosRaw.CodSituacaoEvento.ServerResponseRaw eventSituationCode(EventosRaw.CodSituacaoEvento.ClientRequestRaw request) {
        return http.get(request, EventosRaw.CodSituacaoEvento.ServerResponseRaw.class);
    }

    /** GET /referencias/eventos/codSituacaoEvento */
    public EventosRaw.CodSituacaoEvento.ServerResponseRaw eventSituationCode() {
        return eventSituationCode(new EventosRaw.CodSituacaoEvento.ClientRequestRaw());
    }

    /** GET /referencias/situacoesEvento */
    public EventosRaw.SituacoesEvento.ServerResponseRaw eventSituations(EventosRaw.SituacoesEvento.ClientRequestRaw request) {
        return http.get(request, EventosRaw.SituacoesEvento.ServerResponseRaw.class);
    }

    /** GET /referencias/situacoesEvento */
    public EventosRaw.SituacoesEvento.ServerResponseRaw eventSituations() {
        return eventSituations(new EventosRaw.SituacoesEvento.ClientRequestRaw());
    }

    /** GET /referencias/eventos/codTipoEvento */
    public EventosRaw.CodTipoEvento.ServerResponseRaw eventKindCode(EventosRaw.CodTipoEvento.ClientRequestRaw request) {
        return http.get(request, EventosRaw.CodTipoEvento.ServerResponseRaw.class);
    }

    /** GET /referencias/eventos/codTipoEvento */
    public EventosRaw.CodTipoEvento.ServerResponseRaw eventKindCode() {
        return eventKindCode(new EventosRaw.CodTipoEvento.ClientRequestRaw());
    }

    /** GET /referencias/tiposEvento */
    public EventosRaw.TiposEvento.ServerResponseRaw eventKinds(EventosRaw.TiposEvento.ClientRequestRaw request) {
        return http.get(request, EventosRaw.TiposEvento.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposEvento */
    public EventosRaw.TiposEvento.ServerResponseRaw eventKinds() {
        return eventKinds(new EventosRaw.TiposEvento.ClientRequestRaw());
    }
}
