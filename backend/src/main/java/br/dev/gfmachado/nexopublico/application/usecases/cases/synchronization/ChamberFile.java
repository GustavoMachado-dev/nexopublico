package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

/**
 * Chamber bulk files that the project loads, in load order (each one depends on the previous ones).
 * The resource name is also the name of the script in resources/carga/{recurso}.sql.
 *
 * Reference: https://dadosabertos.camara.leg.br/swagger/api.html#staticfile
 */
public enum ChamberFile {

    // Reference data (complete files, a single file each)
    DEPUTADOS("deputados", "deputados/csv/deputados.csv", Scope.UNICO),
    DEPUTADOS_HISTORICO("deputados_historico", "deputadosHistorico/csv/deputadosHistorico.csv", Scope.UNICO),
    ORGAOS("orgaos", "orgaos/csv/orgaos.csv", Scope.UNICO),
    ORGAOS_DEPUTADOS("orgaos_deputados", "orgaosDeputados/csv/orgaosDeputados-L{ref}.csv", Scope.LEGISLATURA),
    FRENTES("frentes", "frentes/csv/frentes.csv", Scope.UNICO),
    FRENTES_DEPUTADOS("frentes_deputados", "frentesDeputados/csv/frentesDeputados.csv", Scope.UNICO),

    // Per year (the current year's file is regenerated daily by the Chamber)
    PROPOSICOES("proposicoes", "proposicoes/csv/proposicoes-{ref}.csv", Scope.ANO),
    PROPOSICOES_AUTORES("proposicoes_autores", "proposicoesAutores/csv/proposicoesAutores-{ref}.csv", Scope.ANO),
    PROPOSICOES_TEMAS("proposicoes_temas", "proposicoesTemas/csv/proposicoesTemas-{ref}.csv", Scope.ANO),
    PROPOSICOES_TRAMITACOES("proposicoes_tramitacoes",
            "proposicoesTramitacoes/csv/proposicoesTramitacoes-{ref}.csv", Scope.ANO),
    EVENTOS("eventos", "eventos/csv/eventos-{ref}.csv", Scope.ANO),
    EVENTOS_ORGAOS("eventos_orgaos", "eventosOrgaos/csv/eventosOrgaos-{ref}.csv", Scope.ANO),
    EVENTOS_PRESENCA("eventos_presenca",
            "eventosPresencaDeputados/csv/eventosPresencaDeputados-{ref}.csv", Scope.ANO),
    VOTACOES("votacoes", "votacoes/csv/votacoes-{ref}.csv", Scope.ANO),
    VOTACOES_VOTOS("votacoes_votos", "votacoesVotos/csv/votacoesVotos-{ref}.csv", Scope.ANO),
    VOTACOES_ORIENTACOES("votacoes_orientacoes", "votacoesOrientacoes/csv/votacoesOrientacoes-{ref}.csv", Scope.ANO),
    VOTACOES_OBJETOS("votacoes_objetos", "votacoesObjetos/csv/votacoesObjetos-{ref}.csv", Scope.ANO),
    VOTACOES_PROPOSICOES("votacoes_proposicoes", "votacoesProposicoes/csv/votacoesProposicoes-{ref}.csv", Scope.ANO);

    /** Version of the data load scripts; stored in {@code controle.carga}. Increment it when changing any script. */
    public static final int SCRIPTS_VERSION = 1;

    public enum Scope { UNICO, LEGISLATURA, ANO }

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
        if (scope != Scope.UNICO && reference == null) {
            throw new IllegalArgumentException(name() + " exige " + scope.name().toLowerCase());
        }
        return scope == Scope.UNICO ? path : path.replace("{ref}", String.valueOf(reference));
    }
}
