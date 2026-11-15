package br.dev.gfmachado.nexopublico.core.port.consulta;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;

import java.util.Map;
import java.util.Optional;

public interface SpendingQueryPort {

    /** Overview a partir de leitura.gasto_mensal. @param limiteRanking Tamanho do ranking de deputados. */
    SpendingQueries.Overview panorama(SpendingQueries.Filter filtro, int limiteRanking);

    Page<SpendingQueries.Supplier> fornecedores(SpendingQueries.SupplierFilter filtro);

    Optional<SpendingQueries.SupplierDetail> fornecedor(int id, int ano);

    Page<SpendingQueries.UnusualEntry> lancamentosIncomuns(SpendingQueries.UnusualEntriesFilter filtro);

    /** Categorias de despesa (id → nome). */
    Map<Integer, String> categorias();
}
