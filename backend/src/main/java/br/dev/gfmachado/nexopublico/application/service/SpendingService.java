package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.spending.FindSupplierUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.spending.FindSpendingOverviewUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.spending.ListSuppliersUsecase;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Overview de gastos e fornecedores. O panorama fica em cache até a próxima carga. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class SpendingService {

    private final FindSpendingOverviewUsecase overview;
    private final ListSuppliersUsecase fornecedores;
    private final FindSupplierUsecase fornecedor;

    public SpendingService(FindSpendingOverviewUsecase overview, ListSuppliersUsecase fornecedores, FindSupplierUsecase fornecedor) {
        this.overview = overview;
        this.fornecedores = fornecedores;
        this.fornecedor = fornecedor;
    }

    @Cacheable("gastos-panorama")
    public SpendingQueries.Overview overview(SpendingQueries.Filter filter) {
        return overview.execute(filter);
    }

    /** Sem cache quando há busca: o texto é livre, e cada variação seria uma entrada nova. */
    @Cacheable(value = "fornecedores", condition = "#filter.busca() == null || #filter.busca().isBlank()")
    public Page<SpendingQueries.Supplier> fornecedores(SpendingQueries.SupplierFilter filter) {
        return fornecedores.execute(filter);
    }

    public SpendingQueries.SupplierDetail fornecedor(int id, int ano) {
        return fornecedor.execute(new FindSupplierUsecase.Input(id, ano));
    }
}
