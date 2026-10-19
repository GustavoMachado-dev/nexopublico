package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.gastos.BuscarFornecedorUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.gastos.BuscarPanoramaGastosUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.gastos.ListarFornecedoresUsecase;
import br.dev.gfmachado.nexopublico.core.model.Pagina;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Panorama de gastos e fornecedores. O panorama fica em cache até a próxima carga. */
@Service
@Transactional(readOnly = true, timeout = 10)
public class GastosService {

    private final BuscarPanoramaGastosUsecase panorama;
    private final ListarFornecedoresUsecase fornecedores;
    private final BuscarFornecedorUsecase fornecedor;

    public GastosService(BuscarPanoramaGastosUsecase panorama, ListarFornecedoresUsecase fornecedores, BuscarFornecedorUsecase fornecedor) {
        this.panorama = panorama;
        this.fornecedores = fornecedores;
        this.fornecedor = fornecedor;
    }

    @Cacheable("gastos-panorama")
    public GastosConsulta.Panorama panorama(GastosConsulta.Filtro filtro) {
        return panorama.executar(filtro);
    }

    /** Sem cache quando há busca: o texto é livre, e cada variação seria uma entrada nova. */
    @Cacheable(value = "fornecedores", condition = "#filtro.busca() == null || #filtro.busca().isBlank()")
    public Pagina<GastosConsulta.Fornecedor> fornecedores(GastosConsulta.FiltroFornecedores filtro) {
        return fornecedores.executar(filtro);
    }

    public GastosConsulta.FornecedorDetalhe fornecedor(int id, int ano) {
        return fornecedor.executar(new BuscarFornecedorUsecase.Pedido(id, ano));
    }
}
