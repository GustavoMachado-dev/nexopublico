package br.dev.gfmachado.nexopublico.application.usecases.cases.gastos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Suppliers que mais receberam no ano. */
@Component
public class ListSuppliersUsecase implements Usecase<SpendingQueries.SupplierFilter, Page<SpendingQueries.Supplier>> {

    private final SpendingQueryPort porta;

    public ListSuppliersUsecase(SpendingQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public Page<SpendingQueries.Supplier> executar(SpendingQueries.SupplierFilter entrada) {
        return porta.fornecedores(entrada);
    }
}
