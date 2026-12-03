package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

/**
 * Chamber bulk files that the project loads, in load order (each one depends on the previous ones).
 * The resource name is also the name of the script in resources/carga/{recurso}.sql.
 *
 * The reference data comes first (complete files, a single file each), then the per-year files
 * (the current year's file is regenerated daily by the Chamber).
 *
 * Reference: https://dadosabertos.camara.leg.br/swagger/api.html#staticfile
 */
public enum ChamberFile {

    /** Deputies. */
    DEPUTIES("deputados", "deputados/csv/deputados.csv", Scope.SINGLE),

    /** History of the deputies. */
    DEPUTIES_HISTORY("deputados_historico", "deputadosHistorico/csv/deputadosHistorico.csv", Scope.SINGLE),

    /** Legislative bodies. */
    BODIES("orgaos", "orgaos/csv/orgaos.csv", Scope.SINGLE),

    /** Members of the legislative bodies, per legislative term. */
    BODIES_DEPUTIES("orgaos_deputados", "orgaosDeputados/csv/orgaosDeputados-L{ref}.csv", Scope.TERM),

    /** Parliamentary fronts. */
    FRONTS("frentes", "frentes/csv/frentes.csv", Scope.SINGLE),

    /** Members of the parliamentary fronts. */
    FRONTS_DEPUTIES("frentes_deputados", "frentesDeputados/csv/frentesDeputados.csv", Scope.SINGLE),

    /** Legislative proposals. */
    PROPOSALS("proposicoes", "proposicoes/csv/proposicoes-{ref}.csv", Scope.YEAR),

    /** Authors of the legislative proposals. */
    PROPOSALS_AUTHORS("proposicoes_autores", "proposicoesAutores/csv/proposicoesAutores-{ref}.csv", Scope.YEAR),

    /** Topics of the legislative proposals. */
    PROPOSALS_THEMES("proposicoes_temas", "proposicoesTemas/csv/proposicoesTemas-{ref}.csv", Scope.YEAR),

    /** Processing steps of the legislative proposals. */
    PROPOSALS_PROCESSING_STEPS(
        "proposicoes_tramitacoes",
        "proposicoesTramitacoes/csv/proposicoesTramitacoes-{ref}.csv",
        Scope.YEAR
    ),

    /** Events. */
    EVENTS("eventos", "eventos/csv/eventos-{ref}.csv", Scope.YEAR),

    /** Legislative bodies of each event. */
    EVENTS_BODIES("eventos_orgaos", "eventosOrgaos/csv/eventosOrgaos-{ref}.csv", Scope.YEAR),

    /** Deputies' attendance at the events. */
    EVENTS_ATTENDANCE(
        "eventos_presenca",
        "eventosPresencaDeputados/csv/eventosPresencaDeputados-{ref}.csv",
        Scope.YEAR
    ),

    /** Voting events. */
    VOTING_EVENTS("votacoes", "votacoes/csv/votacoes-{ref}.csv", Scope.YEAR),

    /** Deputies' votes in the voting events. */
    VOTING_EVENTS_VOTES("votacoes_votos", "votacoesVotos/csv/votacoesVotos-{ref}.csv", Scope.YEAR),

    /** Caucus guidance in the voting events. */
    VOTING_EVENTS_GUIDANCE("votacoes_orientacoes", "votacoesOrientacoes/csv/votacoesOrientacoes-{ref}.csv", Scope.YEAR),

    /** Items voted in the voting events. */
    VOTING_EVENTS_OBJECTS("votacoes_objetos", "votacoesObjetos/csv/votacoesObjetos-{ref}.csv", Scope.YEAR),

    /** Legislative proposals affected by the voting events. */
    VOTING_EVENTS_PROPOSALS("votacoes_proposicoes", "votacoesProposicoes/csv/votacoesProposicoes-{ref}.csv", Scope.YEAR);

    /** Version of the data load scripts; stored in {@code controle.carga}. Increment it when changing any script. */
    public static final int SCRIPTS_VERSION = 1;

    /** How many files a resource has, and what its reference is. */
    public enum Scope {

        /** A single file, with no reference. */
        SINGLE,

        /** One file per legislative term. */
        TERM,

        /** One file per year. */
        YEAR
    }

    private final String resource;
    private final String path;
    private final Scope scope;

    /**
     * Describes a file of the Chamber.
     *
     * @param resource name of the resource and of its data load script
     * @param path relative path of the file, with {ref} where the year or legislative term goes
     */
    ChamberFile(String resource, String path, Scope scope) {
        this.resource = resource;
        this.path = path;
        this.scope = scope;
    }

    /** Name of the resource, which is also the name of its data load script. */
    public String resource() {
        return resource;
    }

    /** How many files the resource has. */
    public Scope scope() {
        return scope;
    }

    /**
     * Relative path of the file; {@code reference} is the year or the legislative term (ignored if
     * SINGLE).
     *
     * @throws IllegalArgumentException when a per-term or per-year file has no reference
     */
    public String path(Integer reference) {
        if (scope != Scope.SINGLE && reference == null) {
            throw new IllegalArgumentException(resource + " exige " + (scope == Scope.TERM ? "legislatura" : "ano"));
        }

        return scope == Scope.SINGLE ? path : path.replace("{ref}", String.valueOf(reference));
    }
}
