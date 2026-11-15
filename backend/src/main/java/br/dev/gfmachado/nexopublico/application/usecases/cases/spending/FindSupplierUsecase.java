package br.dev.gfmachado.nexopublico.application.usecases.cases.spending;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.query.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Detail do fornecedor no ano: deputados que pagaram, série mensal e categorias. */
@Component
public class FindSupplierUsecase implements Usecase<FindSupplierUsecase.Input, SpendingQueries.SupplierDetail> {

    public record Input(int id, int year) {}

    private final SpendingQueryPort port;

    public FindSupplierUsecase(SpendingQueryPort port) {
        this.port = port;
    }

    @Override
    public SpendingQueries.SupplierDetail execute(Input input) {
        return port.supplier(input.id(), input.year()).orElseThrow(() -> new ResourceNotFoundException("fornecedor", input.id()));
    }
}
