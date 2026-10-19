package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO.Situacao;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

/**
 * Todos os arquivos de um ano (proposições, eventos, votações), as despesas e, se algo mudou, os resumos.
 * Pressupõe os cadastros carregados (deputados, órgãos). Para na primeira falha.
 *
 * Como a Câmara regenera diariamente os arquivos do ano corrente, rodar esta carga todo dia é a
 * sincronização: arquivos sem mudança são pulados pelo hash.
 */
@Component
public class CarregarAnoUsecase implements Usecase<CarregarAnoUsecase.Pedido, List<ResultadoCargaDTO>> {

    public record Pedido(int ano, boolean forcar) {}

    private final CarregarArquivoUsecase arquivo;
    private final CarregarDespesasAnoUsecase despesas;
    private final RecalcularResumosAnoUsecase resumos;

    public CarregarAnoUsecase(CarregarArquivoUsecase arquivo, CarregarDespesasAnoUsecase despesas,
                              RecalcularResumosAnoUsecase resumos) {
        this.arquivo = arquivo;
        this.despesas = despesas;
        this.resumos = resumos;
    }

    @Override
    public List<ResultadoCargaDTO> executar(Pedido pedido) {
        List<Supplier<ResultadoCargaDTO>> etapas = new ArrayList<>();
        Arrays.stream(ArquivoCamara.values())
                .filter(a -> a.escopo() == ArquivoCamara.Escopo.ANO)
                .forEach(a -> etapas.add(() -> arquivo.executar(
                        new CarregarArquivoUsecase.Pedido(a, pedido.ano(), pedido.forcar()))));
        etapas.add(() -> despesas.executar(pedido.ano()));

        List<ResultadoCargaDTO> resultados = new ArrayList<>(EtapasDeCarga.executar(etapas));
        boolean falhou = resultados.stream().anyMatch(r -> r.situacao() == Situacao.FALHOU || r.situacao() == Situacao.RECUSADA);
        boolean mudou = resultados.stream().anyMatch(r -> r.situacao() == Situacao.CONCLUIDA);
        if (!falhou && (mudou || pedido.forcar())) {
            resultados.addAll(EtapasDeCarga.executar(List.of(() -> resumos.executar(pedido.ano()))));
        }
        return resultados;
    }
}
