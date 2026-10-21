package br.dev.gfmachado.nexopublico.application.usecases.cases.exportacao;

import br.dev.gfmachado.nexopublico.application.dto.BaseDadosResultadoDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.Exportacao;
import br.dev.gfmachado.nexopublico.core.port.ArmazenamentoExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoPorta;
import br.dev.gfmachado.nexopublico.core.port.ExportacaoRegistroPorta;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Catálogo da base para download: cada conjunto com o dicionário, os arquivos atuais e as cargas de origem. Só
 * entram arquivos que estão no disco: um registro sem arquivo (volume perdido ou limpo) não vira link quebrado;
 * RepararExportacoesUsecase o gera de novo.
 */
@Component
public class ListarExportacoesUsecase implements Usecase<Void, List<BaseDadosResultadoDTO>> {

    private final ExportacaoRegistroPorta registro;
    private final ExportacaoPorta exportacao;
    private final ArmazenamentoExportacaoPorta armazenamento;

    public ListarExportacoesUsecase(ExportacaoRegistroPorta registro, ExportacaoPorta exportacao,
                                    ArmazenamentoExportacaoPorta armazenamento) {
        this.registro = registro;
        this.exportacao = exportacao;
        this.armazenamento = armazenamento;
    }

    @Override
    public List<BaseDadosResultadoDTO> executar(Void entrada) {
        Map<ConjuntoExportacao, List<Exportacao>> porConjunto =
                registro.atuais().stream().filter(e -> armazenamento.existe(e.arquivo()))
                        .collect(Collectors.groupingBy(Exportacao::conjunto));
        return Arrays.stream(ConjuntoExportacao.values())
                .map(c -> {
                    List<Exportacao> arquivos = porConjunto.getOrDefault(c, List.of());
                    List<Integer> cargas = arquivos.stream().flatMap(a -> a.cargas().stream()).distinct().sorted().toList();
                    return new BaseDadosResultadoDTO(c, exportacao.dicionario(c), arquivos, exportacao.origens(cargas));
                })
                .toList();
    }
}
