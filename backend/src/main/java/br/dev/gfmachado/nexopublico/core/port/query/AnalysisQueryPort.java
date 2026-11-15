package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;

import java.util.List;

/** Data brutos para as análises numéricas feitas em memória no core. */
public interface AnalysisQueryPort {

    /** Votos Sim/Não nas votações nominais do Plenário da legislatura. */
    List<AnalysisQueries.BinaryVote> plenaryVotes(int legislatura);

    /** Party e UF mais recentes de cada deputado da legislatura (id da Câmara). */
    List<AnalysisQueries.DeputyRef> deputados(int legislatura);

    /** Membros (ids de deputado) de cada frente da legislatura. */
    List<AnalysisQueries.FrontMembers> frontMembers(int legislatura);

    /** Tempo de passagem por órgão nas tramitações do ano; tipos = siglas (ex.: PL) ou vazio para todos. */
    List<AnalysisQueries.Bottleneck> bottlenecks(int ano, List<String> tipos, int minimoPassagens);
}
