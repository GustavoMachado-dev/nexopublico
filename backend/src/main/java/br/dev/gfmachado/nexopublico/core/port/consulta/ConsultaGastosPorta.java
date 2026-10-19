package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;

import java.util.Map;
import java.util.Optional;

public interface ConsultaGastosPorta {

    /** Panorama a partir de leitura.gasto_mensal. @param limiteRanking Tamanho do ranking de deputados. */
    GastosConsulta.Panorama panorama(GastosConsulta.Filtro filtro, int limiteRanking);

    Pagina<GastosConsulta.Fornecedor> fornecedores(GastosConsulta.FiltroFornecedores filtro);

    Optional<GastosConsulta.FornecedorDetalhe> fornecedor(int id, int ano);

    Pagina<GastosConsulta.LancamentoIncomum> lancamentosIncomuns(GastosConsulta.FiltroIncomuns filtro);

    /** Categorias de despesa (id → nome). */
    Map<Integer, String> categorias();
}
