package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.EventosRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para eventos: um método por endpoint de EventosRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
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
    public EventosRaw.Deputados.ServerResponseRaw deputados(EventosRaw.Deputados.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Deputados.ServerResponseRaw.class);
    }

    /** GET /eventos/{id}/orgaos */
    public EventosRaw.Orgaos.ServerResponseRaw orgaos(EventosRaw.Orgaos.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Orgaos.ServerResponseRaw.class);
    }

    /** GET /eventos/{id}/pauta */
    public EventosRaw.Pauta.ServerResponseRaw agenda(EventosRaw.Pauta.ClientRequestRaw request) {
        return http.get(request, EventosRaw.Pauta.ServerResponseRaw.class);
    }

    /** GET /eventos/{id}/votacoes */
    public EventosRaw.Votacoes.ServerResponseRaw votacoes(EventosRaw.Votacoes.ClientRequestRaw request) {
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
    public EventosRaw.CodTipoEvento.ServerResponseRaw codTipoEvento(EventosRaw.CodTipoEvento.ClientRequestRaw request) {
        return http.get(request, EventosRaw.CodTipoEvento.ServerResponseRaw.class);
    }

    /** GET /referencias/eventos/codTipoEvento */
    public EventosRaw.CodTipoEvento.ServerResponseRaw codTipoEvento() {
        return codTipoEvento(new EventosRaw.CodTipoEvento.ClientRequestRaw());
    }

    /** GET /referencias/tiposEvento */
    public EventosRaw.TiposEvento.ServerResponseRaw tiposEvento(EventosRaw.TiposEvento.ClientRequestRaw request) {
        return http.get(request, EventosRaw.TiposEvento.ServerResponseRaw.class);
    }

    /** GET /referencias/tiposEvento */
    public EventosRaw.TiposEvento.ServerResponseRaw tiposEvento() {
        return tiposEvento(new EventosRaw.TiposEvento.ClientRequestRaw());
    }
}
