package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.LimiteExcedidoException;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;
import br.dev.gfmachado.nexopublico.core.port.AcessoArquivoPorta;
import br.dev.gfmachado.nexopublico.core.port.ArmazenamentoExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoRegistroPorta;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Arquivo atual de um conjunto e ano, para download. Um download novo (sem Range, ou com Range a partir do byte
 * zero) gasta uma da cota do cliente ({@link DownloadsPorCliente}) e conta em acessos a arquivos; a continuação
 * de um download interrompido e a revalidação (If-None-Match) não gastam.
 */
@Component
public class AbrirExportacaoUsecase implements Usecase<AbrirExportacaoUsecase.Pedido, AbrirExportacaoUsecase.Arquivo> {

    /** @param novo Se é o início de um download (ver acima). */
    public record Pedido(ConjuntoExportacao conjunto, int ano, String cliente, boolean novo, LocalDate dia) {}

    public record Arquivo(Exportacao exportacao, Path caminho) {}

    private final ExportacaoRegistroPorta registro;
    private final ArmazenamentoExportacaoPorta armazenamento;
    private final DownloadsPorCliente porCliente;
    private final AcessoArquivoPorta acessos;

    public AbrirExportacaoUsecase(ExportacaoRegistroPorta registro, ArmazenamentoExportacaoPorta armazenamento,
                                  DownloadsPorCliente porCliente, AcessoArquivoPorta acessos) {
        this.registro = registro;
        this.armazenamento = armazenamento;
        this.porCliente = porCliente;
        this.acessos = acessos;
    }

    @Override
    public Arquivo executar(Pedido pedido) {
        // Registro sem arquivo no disco (volume perdido ou limpo): 404, sem gastar a cota; o reparo o gera de novo.
        Exportacao e = registro.atual(pedido.conjunto(), pedido.ano())
                .filter(x -> armazenamento.existe(x.arquivo()))
                .orElseThrow(() -> new RecursoNaoEncontradoException("arquivo da base", pedido.conjunto().codigo() + "/" + pedido.ano()));
        if (pedido.novo()) {
            if (!porCliente.contar(pedido.cliente())) {
                throw new LimiteExcedidoException("Este endereço IP atingiu o máximo de " + DownloadsPorCliente.MAXIMO_POR_HORA
                        + " downloads da base por hora. Tente de novo mais tarde.", 3600);
            }
            acessos.registrar(pedido.dia(), "download", pedido.conjunto().codigo());
        }
        return new Arquivo(e, armazenamento.caminho(e.arquivo()));
    }
}
