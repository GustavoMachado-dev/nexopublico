package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;

import java.util.Map;
import java.util.Optional;

public interface SpendingQueryPort {

    /** Overview a partir de leitura.gasto_mensal. @param rankingLimit Tamanho do ranking de deputados. */
    SpendingQueries.Overview overview(SpendingQueries.Filter filter, int rankingLimit);

    Page<SpendingQueries.Supplier> suppliers(SpendingQueries.SupplierFilter filter);

    Optional<SpendingQueries.SupplierDetail> supplier(int id, int year);

    Page<SpendingQueries.UnusualEntry> unusualEntries(SpendingQueries.UnusualEntriesFilter filter);

    /** Categorias de despesa (id → nome). */
    Map<Integer, String> categories();
}
