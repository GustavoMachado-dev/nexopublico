package br.dev.gfmachado.nexopublico.application.usecases.cases.gastos;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.port.consulta.SpendingQueryPort;
import org.springframework.stereotype.Component;

/** Detail do fornecedor no ano: deputados que pagaram, série mensal e categorias. */
@Component
public class FindSupplierUsecase implements Usecase<FindSupplierUsecase.Input, SpendingQueries.SupplierDetail> {

    public record Input(int id, int ano) {}

    private final SpendingQueryPort porta;

    public FindSupplierUsecase(SpendingQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public SpendingQueries.SupplierDetail executar(Input pedido) {
        return porta.fornecedor(pedido.id(), pedido.ano()).orElseThrow(() -> new ResourceNotFoundException("fornecedor", pedido.id()));
    }
}
