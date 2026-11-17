package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

/**
 * Chamber bulk files that the project loads, in load order (each one depends on the previous ones).
 * The resource name is also the name of the script in resources/carga/{recurso}.sql.
 *
 * Reference: https://dadosabertos.camara.leg.br/swagger/api.html#staticfile
 */
public enum ChamberFile {

    // Reference data (complete files, a single file each)
    DEPUTIES("deputados", "deputados/csv/deputados.csv", Scope.SINGLE),
    DEPUTIES_HISTORY("deputados_historico", "deputadosHistorico/csv/deputadosHistorico.csv", Scope.SINGLE),
    BODIES("orgaos", "orgaos/csv/orgaos.csv", Scope.SINGLE),
    BODIES_DEPUTIES("orgaos_deputados", "orgaosDeputados/csv/orgaosDeputados-L{ref}.csv", Scope.TERM),
    FRONTS("frentes", "frentes/csv/frentes.csv", Scope.SINGLE),
    FRONTS_DEPUTIES("frentes_deputados", "frentesDeputados/csv/frentesDeputados.csv", Scope.SINGLE),

    // Per year (the current year's file is regenerated daily by the Chamber)
    PROPOSALS("proposicoes", "proposicoes/csv/proposicoes-{ref}.csv", Scope.YEAR),
    PROPOSALS_AUTHORS("proposicoes_autores", "proposicoesAutores/csv/proposicoesAutores-{ref}.csv", Scope.YEAR),
    PROPOSALS_THEMES("proposicoes_temas", "proposicoesTemas/csv/proposicoesTemas-{ref}.csv", Scope.YEAR),
    PROPOSALS_PROCESSING_STEPS("proposicoes_tramitacoes",
            "proposicoesTramitacoes/csv/proposicoesTramitacoes-{ref}.csv", Scope.YEAR),
    EVENTS("eventos", "eventos/csv/eventos-{ref}.csv", Scope.YEAR),
    EVENTS_BODIES("eventos_orgaos", "eventosOrgaos/csv/eventosOrgaos-{ref}.csv", Scope.YEAR),
    EVENTS_ATTENDANCE("eventos_presenca",
            "eventosPresencaDeputados/csv/eventosPresencaDeputados-{ref}.csv", Scope.YEAR),
    VOTING_EVENTS("votacoes", "votacoes/csv/votacoes-{ref}.csv", Scope.YEAR),
    VOTING_EVENTS_VOTES("votacoes_votos", "votacoesVotos/csv/votacoesVotos-{ref}.csv", Scope.YEAR),
    VOTING_EVENTS_GUIDANCE("votacoes_orientacoes", "votacoesOrientacoes/csv/votacoesOrientacoes-{ref}.csv", Scope.YEAR),
    VOTING_EVENTS_OBJECTS("votacoes_objetos", "votacoesObjetos/csv/votacoesObjetos-{ref}.csv", Scope.YEAR),
    VOTING_EVENTS_PROPOSALS("votacoes_proposicoes", "votacoesProposicoes/csv/votacoesProposicoes-{ref}.csv", Scope.YEAR);

    /** Version of the data load scripts; stored in {@code controle.carga}. Increment it when changing any script. */
    public static final int SCRIPTS_VERSION = 1;

    public enum Scope { SINGLE, TERM, YEAR }

    private final String resource;
    private final String path;
    private final Scope scope;

    ChamberFile(String resource, String path, Scope scope) {
        this.resource = resource;
        this.path = path;
        this.scope = scope;
    }

    public String resource() { return resource; }
    public Scope scope()  { return scope; }

    /** Relative path of the file; {@code reference} is the year or the legislative term (ignored if UNICO). */
    public String path(Integer reference) {
        if (scope != Scope.SINGLE && reference == null) {
            throw new IllegalArgumentException(resource + " exige " + (scope == Scope.TERM ? "legislatura" : "ano"));
        }
        return scope == Scope.SINGLE ? path : path.replace("{ref}", String.valueOf(reference));
    }
}
