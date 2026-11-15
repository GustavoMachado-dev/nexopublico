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

    private final FindSpendingOverviewUsecase panorama;
    private final ListSuppliersUsecase fornecedores;
    private final FindSupplierUsecase fornecedor;

    public SpendingService(FindSpendingOverviewUsecase panorama, ListSuppliersUsecase fornecedores, FindSupplierUsecase fornecedor) {
        this.panorama = panorama;
        this.fornecedores = fornecedores;
        this.fornecedor = fornecedor;
    }

    @Cacheable("gastos-panorama")
    public SpendingQueries.Overview panorama(SpendingQueries.Filter filtro) {
        return panorama.executar(filtro);
    }

    /** Sem cache quando há busca: o texto é livre, e cada variação seria uma entrada nova. */
    @Cacheable(value = "fornecedores", condition = "#filtro.busca() == null || #filtro.busca().isBlank()")
    public Page<SpendingQueries.Supplier> fornecedores(SpendingQueries.SupplierFilter filtro) {
        return fornecedores.executar(filtro);
    }

    public SpendingQueries.SupplierDetail fornecedor(int id, int ano) {
        return fornecedor.executar(new FindSupplierUsecase.Input(id, ano));
    }
}
