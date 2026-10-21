package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.BaseDadosResultadoDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.AbrirExportacaoUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.GerarExportacoesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.ListarExportacoesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao.RepararExportacoesUsecase;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

/**
 * Base para download: geração dos arquivos (chamada por SincronizacaoService ao fim das cargas, dentro da trava
 * delas), catálogo e abertura para download.
 */
@Service
public class ExportacaoService {

    private final GerarExportacoesUsecase gerar;
    private final ListarExportacoesUsecase listar;
    private final AbrirExportacaoUsecase abrir;
    private final RepararExportacoesUsecase reparar;

    public ExportacaoService(GerarExportacoesUsecase gerar, ListarExportacoesUsecase listar, AbrirExportacaoUsecase abrir,
                             RepararExportacoesUsecase reparar) {
        this.gerar = gerar;
        this.listar = listar;
        this.abrir = abrir;
        this.reparar = reparar;
    }

    /** Gera de novo os arquivos registrados que faltam no disco. Chamado por SincronizacaoService, na trava das cargas. */
    public List<Exportacao> reparar() {
        return reparar.executar(null);
    }

    /** Sem transação própria: cada conjunto lê numa transação somente leitura e registra noutra (ver adapters). */
    public List<Exportacao> gerar(int ano, Set<ConjuntoExportacao> conjuntos) {
        return gerar.executar(new GerarExportacoesUsecase.Pedido(ano, conjuntos));
    }

    @Transactional(readOnly = true, timeout = 10)
    public List<BaseDadosResultadoDTO> catalogo() {
        return listar.executar(null);
    }

    @Transactional(timeout = 5)
    public AbrirExportacaoUsecase.Arquivo abrir(AbrirExportacaoUsecase.Pedido pedido) {
        return abrir.executar(pedido);
    }
}
