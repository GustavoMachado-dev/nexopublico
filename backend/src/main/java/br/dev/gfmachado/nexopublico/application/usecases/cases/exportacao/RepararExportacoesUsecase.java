package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;
import br.dev.gfmachado.nexopublico.core.port.ArmazenamentoExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoRegistroPorta;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Gera de novo os arquivos registrados como atuais que não estão no disco (volume perdido, limpo ou trocado). Sem
 * isto, o registro continuaria apontando para um arquivo inexistente até a próxima carga que mudasse aquele ano.
 *
 * @return os arquivos gerados de novo.
 */
@Component
public class RepararExportacoesUsecase implements Usecase<Void, List<Exportacao>> {

    private final ExportacaoRegistroPorta registro;
    private final ArmazenamentoExportacaoPorta armazenamento;
    private final GerarExportacoesUsecase gerar;

    public RepararExportacoesUsecase(ExportacaoRegistroPorta registro, ArmazenamentoExportacaoPorta armazenamento,
                                     GerarExportacoesUsecase gerar) {
        this.registro = registro;
        this.armazenamento = armazenamento;
        this.gerar = gerar;
    }

    @Override
    public List<Exportacao> executar(Void entrada) {
        Map<Integer, Set<ConjuntoExportacao>> faltando = registro.atuais().stream()
                .filter(e -> !armazenamento.existe(e.arquivo()))
                .collect(Collectors.groupingBy(Exportacao::ano, TreeMap::new,
                        Collectors.mapping(Exportacao::conjunto, Collectors.toSet())));
        return faltando.entrySet().stream()
                .flatMap(a -> gerar.executar(new GerarExportacoesUsecase.Pedido(a.getKey(), a.getValue())).stream())
                .toList();
    }
}
