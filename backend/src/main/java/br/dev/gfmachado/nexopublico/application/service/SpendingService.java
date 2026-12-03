package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.spending.FindSupplierUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.spending.FindSpendingOverviewUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.spending.ListSuppliersUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Spending overview and suppliers. The overview stays cached until the next data load. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class SpendingService {

    private final FindSpendingOverviewUsecase overview;
    private final ListSuppliersUsecase suppliers;
    private final FindSupplierUsecase supplier;

    /** Receives the overview, supplier list and supplier detail use cases. */
    public SpendingService(
        FindSpendingOverviewUsecase overview,
        ListSuppliersUsecase suppliers,
        FindSupplierUsecase supplier
    ) {
        this.overview = overview;
        this.suppliers = suppliers;
        this.supplier = supplier;
    }

    /** Spending overview for the filter, cached. */
    @Cacheable("gastos-panorama")
    public SpendingQueries.Overview overview(SpendingQueries.Filter filter) {
        return overview.execute(filter);
    }

    /** No cache when there is a search: the text is free-form, and each variation would be a new entry. */
    @Cacheable(
        value = "fornecedores",
        condition = "#filter.search() == null || #filter.search().isBlank()"
    )
    public Page<SpendingQueries.Supplier> suppliers(SpendingQueries.SupplierFilter filter) {
        return suppliers.execute(filter);
    }

    /** Detail of a supplier in the year. */
    public SpendingQueries.SupplierDetail supplier(int id, int year) {
        return supplier.execute(new FindSupplierUsecase.Input(id, year));
    }
}
