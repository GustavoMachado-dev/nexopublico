package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;

import java.util.List;

public interface ReferencesQueryPort {

    /** Valores para os filtros; partidos e órgãos são os com atividade na legislatura. */
    ReferenceQueries.References references(int legislatura);

    /** Até {@code limite} resultados por tipo. */
    ReferenceQueries.GlobalSearch search(String texto, int limite);

    ReferenceQueries.DataStatus dataStatus();

    /** Última atualização, recusas e avisos das cargas de arquivo. */
    ReferenceQueries.DataLoadsStatus loadsStatus();

    List<ReferenceQueries.DataLoad> recentLoads(int limite);

    /** LegislativeTerm mais recente cadastrada. */
    int legislaturaAtual();
}
