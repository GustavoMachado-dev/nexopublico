package br.dev.gfmachado.nexopublico.application.usecases.cases.spending;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Suppliers that received the most in the year. */
@Component
public class ListSuppliersUsecase implements Usecase<SpendingQueries.SupplierFilter, Page<SpendingQueries.Supplier>> {

    private final SpendingQueryPort port;

    /** Uses the spending queries to read the page. */
    public ListSuppliersUsecase(SpendingQueryPort port) {
        this.port = port;
    }

    /** Reads the page of suppliers that matches the filter. */
    @Override
    public Page<SpendingQueries.Supplier> execute(SpendingQueries.SupplierFilter entry) {
        return port.suppliers(entry);
    }
}
