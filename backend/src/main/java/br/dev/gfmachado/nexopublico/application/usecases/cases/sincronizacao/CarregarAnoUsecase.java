package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO.Situacao;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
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
        return executar(pedido, r -> {});
    }

    /** @param aoConcluirEtapa chamado a cada etapa concluída, para o acompanhamento ao vivo (ver {@link EtapasDeCarga}). */
    public List<ResultadoCargaDTO> executar(Pedido pedido, Consumer<ResultadoCargaDTO> aoConcluirEtapa) {
        List<Supplier<ResultadoCargaDTO>> etapas = new ArrayList<>();
        Arrays.stream(ArquivoCamara.values())
                .filter(a -> a.escopo() == ArquivoCamara.Escopo.ANO)
                .forEach(a -> etapas.add(() -> arquivo.executar(
                        new CarregarArquivoUsecase.Pedido(a, pedido.ano(), pedido.forcar()))));
        etapas.add(() -> despesas.executar(pedido.ano()));
        return comResumos(pedido.ano(), pedido.forcar(), etapas, aoConcluirEtapa);
    }

    /**
     * Grupo de arquivos anuais que podem ser carregados sozinhos, por compartilharem um tema e serem
     * atualizados juntos pela Câmara. Cada um corresponde a um prefixo de {@link ArquivoCamara}.
     */
    public enum Grupo {
        PROPOSICOES, EVENTOS, VOTACOES;
    }

    /** Carrega só os arquivos anuais de um grupo (e recalcula os resumos se algo mudou). */
    public List<ResultadoCargaDTO> executarGrupo(int ano, Grupo grupo, boolean forcar,
                                                 Consumer<ResultadoCargaDTO> aoConcluirEtapa) {
        List<Supplier<ResultadoCargaDTO>> etapas = Arrays.stream(ArquivoCamara.values())
                .filter(a -> a.escopo() == ArquivoCamara.Escopo.ANO && a.name().startsWith(grupo.name()))
                .<Supplier<ResultadoCargaDTO>>map(a -> () -> arquivo.executar(new CarregarArquivoUsecase.Pedido(a, ano, forcar)))
                .toList();
        return comResumos(ano, forcar, new ArrayList<>(etapas), aoConcluirEtapa);
    }

    private List<ResultadoCargaDTO> comResumos(int ano, boolean forcar, List<Supplier<ResultadoCargaDTO>> etapas,
                                               Consumer<ResultadoCargaDTO> aoConcluirEtapa) {
        List<ResultadoCargaDTO> resultados = new ArrayList<>(EtapasDeCarga.executar(etapas, aoConcluirEtapa));
        boolean falhou = resultados.stream().anyMatch(r -> r.situacao() == Situacao.FALHOU || r.situacao() == Situacao.RECUSADA);
        boolean mudou = resultados.stream().anyMatch(r -> r.situacao() == Situacao.CONCLUIDA);
        if (!falhou && (mudou || forcar)) {
            resultados.addAll(EtapasDeCarga.executar(List.of(() -> resumos.executar(ano)), aoConcluirEtapa));
        }
        return resultados;
    }
}
