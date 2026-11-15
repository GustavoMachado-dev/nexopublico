package br.dev.gfmachado.nexopublico.infrastructure.chamber.client;

import br.dev.gfmachado.nexopublico.infrastructure.chamber.ChamberHttpClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.DeputadosRaw;
import org.springframework.stereotype.Component;

/**
 * Client da API da Câmara para deputados: um método por endpoint de DeputadosRaw.
 * Os parâmetros de cada chamada estão documentados no ClientRequestRaw correspondente.
 */
@Component
public class DeputiesClient {

    private final ChamberHttpClient http;

    public DeputiesClient(ChamberHttpClient http) {
        this.http = http;
    }

    /** GET /deputados */
    public DeputadosRaw.Listar.ServerResponseRaw listar(DeputadosRaw.Listar.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Listar.ServerResponseRaw.class);
    }

    /** GET /deputados/{id} */
    public DeputadosRaw.BuscarPorId.ServerResponseRaw buscarPorId(DeputadosRaw.BuscarPorId.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.BuscarPorId.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/despesas */
    public DeputadosRaw.Despesas.ServerResponseRaw despesas(DeputadosRaw.Despesas.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Despesas.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/discursos */
    public DeputadosRaw.Discursos.ServerResponseRaw discursos(DeputadosRaw.Discursos.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Discursos.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/eventos */
    public DeputadosRaw.Eventos.ServerResponseRaw eventos(DeputadosRaw.Eventos.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Eventos.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/frentes */
    public DeputadosRaw.Frentes.ServerResponseRaw frentes(DeputadosRaw.Frentes.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Frentes.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/historico */
    public DeputadosRaw.Historico.ServerResponseRaw historico(DeputadosRaw.Historico.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Historico.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/historico-old */
    public DeputadosRaw.HistoricoOld.ServerResponseRaw historicoOld(DeputadosRaw.HistoricoOld.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.HistoricoOld.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/mandatosExternos */
    public DeputadosRaw.MandatosExternos.ServerResponseRaw mandatosExternos(DeputadosRaw.MandatosExternos.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.MandatosExternos.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/ocupacoes */
    public DeputadosRaw.Ocupacoes.ServerResponseRaw ocupacoes(DeputadosRaw.Ocupacoes.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Ocupacoes.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/orgaos */
    public DeputadosRaw.Orgaos.ServerResponseRaw orgaos(DeputadosRaw.Orgaos.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Orgaos.ServerResponseRaw.class);
    }

    /** GET /deputados/{id}/profissoes */
    public DeputadosRaw.Profissoes.ServerResponseRaw profissoes(DeputadosRaw.Profissoes.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Profissoes.ServerResponseRaw.class);
    }

    /** GET /legislaturas/{id}/mesa */
    public DeputadosRaw.Mesa.ServerResponseRaw mesa(DeputadosRaw.Mesa.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.Mesa.ServerResponseRaw.class);
    }

    /** GET /referencias/deputados/codSituacao */
    public DeputadosRaw.CodSituacao.ServerResponseRaw codSituacao(DeputadosRaw.CodSituacao.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.CodSituacao.ServerResponseRaw.class);
    }

    /** GET /referencias/deputados/codSituacao */
    public DeputadosRaw.CodSituacao.ServerResponseRaw codSituacao() {
        return codSituacao(new DeputadosRaw.CodSituacao.ClientRequestRaw());
    }

    /** GET /referencias/situacoesDeputado */
    public DeputadosRaw.SituacoesDeputado.ServerResponseRaw situacoesDeputado(DeputadosRaw.SituacoesDeputado.ClientRequestRaw request) {
        return http.get(request, DeputadosRaw.SituacoesDeputado.ServerResponseRaw.class);
    }

    /** GET /referencias/situacoesDeputado */
    public DeputadosRaw.SituacoesDeputado.ServerResponseRaw situacoesDeputado() {
        return situacoesDeputado(new DeputadosRaw.SituacoesDeputado.ClientRequestRaw());
    }
}
