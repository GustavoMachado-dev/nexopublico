package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;

import java.util.List;

public interface ReferencesQueryPort {

    /** Valores para os filtros; partidos e órgãos são os com atividade na legislatura. */
    ReferenceQueries.References referencias(int legislatura);

    /** Até {@code limite} resultados por tipo. */
    ReferenceQueries.GlobalSearch pesquisar(String texto, int limite);

    ReferenceQueries.DataStatus situacaoDados();

    /** Última atualização, recusas e avisos das cargas de arquivo. */
    ReferenceQueries.DataLoadsStatus situacaoCargas();

    List<ReferenceQueries.DataLoad> cargasRecentes(int limite);

    /** LegislativeTerm mais recente cadastrada. */
    int legislaturaAtual();
}
