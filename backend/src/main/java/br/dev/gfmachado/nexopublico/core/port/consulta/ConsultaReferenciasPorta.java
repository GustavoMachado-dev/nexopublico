package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;

import java.util.List;

public interface ConsultaReferenciasPorta {

    /** Valores para os filtros; partidos e órgãos são os com atividade na legislatura. */
    ReferenciasConsulta.Referencias referencias(int legislatura);

    /** Até {@code limite} resultados por tipo. */
    ReferenciasConsulta.BuscaGlobal pesquisar(String texto, int limite);

    ReferenciasConsulta.SituacaoDados situacaoDados();

    /** Última atualização, recusas e avisos das cargas de arquivo. */
    ReferenciasConsulta.SituacaoCargas situacaoCargas();

    List<ReferenciasConsulta.Carga> cargasRecentes(int limite);

    /** Legislatura mais recente cadastrada. */
    int legislaturaAtual();
}
