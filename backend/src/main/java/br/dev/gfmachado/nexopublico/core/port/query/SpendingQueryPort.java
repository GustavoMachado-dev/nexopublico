package br.dev.gfmachado.nexopublico.core.port.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;

import java.util.Map;
import java.util.Optional;

public interface SpendingQueryPort {

    /** Overview built from {@code leitura.gasto_mensal}. @param rankingLimit Size of the deputy ranking. */
    SpendingQueries.Overview overview(SpendingQueries.Filter filter, int rankingLimit);

    Page<SpendingQueries.Supplier> suppliers(SpendingQueries.SupplierFilter filter);

    Optional<SpendingQueries.SupplierDetail> supplier(int id, int year);

    Page<SpendingQueries.UnusualEntry> unusualEntries(SpendingQueries.UnusualEntriesFilter filter);

    /** Expense categories (id → name). */
    Map<Integer, String> categories();
}
