package br.dev.gfmachado.nexopublico.application.usecases.cases.spending;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Supplier detail in the year: deputies who paid, monthly series and categories. */
@Component
public class FindSupplierUsecase implements Usecase<FindSupplierUsecase.Input, SpendingQueries.SupplierDetail> {

    /** Carries the supplier's id and the year. */
    public record Input(
        int id,
        int year
    ) {}

    private final SpendingQueryPort port;

    /** Uses the spending queries to read the supplier. */
    public FindSupplierUsecase(SpendingQueryPort port) {
        this.port = port;
    }

    /**
     * Reads the supplier's detail in the year.
     *
     * @throws ResourceNotFoundException (404) when the supplier has no detail for the year
     */
    @Override
    public SpendingQueries.SupplierDetail execute(Input input) {
        return (
            port.supplier(input.id(), input.year())
            .orElseThrow(() -> new ResourceNotFoundException("fornecedor", input.id()))
        );
    }
}
