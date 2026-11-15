package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO.Situation;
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
public class LoadYearUsecase implements Usecase<LoadYearUsecase.Input, List<DataLoadResultDTO>> {

    public record Input(int ano, boolean forcar) {}

    private final LoadFileUsecase arquivo;
    private final LoadYearExpensesUsecase despesas;
    private final RecalculateYearSummariesUsecase resumos;

    public LoadYearUsecase(LoadFileUsecase arquivo, LoadYearExpensesUsecase despesas,
                              RecalculateYearSummariesUsecase resumos) {
        this.arquivo = arquivo;
        this.despesas = despesas;
        this.resumos = resumos;
    }

    @Override
    public List<DataLoadResultDTO> executar(Input pedido) {
        return executar(pedido, r -> {});
    }

    /** @param aoConcluirEtapa chamado a cada etapa concluída, para o acompanhamento ao vivo (ver {@link DataLoadSteps}). */
    public List<DataLoadResultDTO> executar(Input pedido, Consumer<DataLoadResultDTO> aoConcluirEtapa) {
        List<Supplier<DataLoadResultDTO>> etapas = new ArrayList<>();
        Arrays.stream(ChamberFile.values())
                .filter(a -> a.escopo() == ChamberFile.Scope.ANO)
                .forEach(a -> etapas.add(() -> arquivo.executar(
                        new LoadFileUsecase.Input(a, pedido.ano(), pedido.forcar()))));
        etapas.add(() -> despesas.executar(pedido.ano()));
        return comResumos(pedido.ano(), pedido.forcar(), etapas, aoConcluirEtapa);
    }

    /**
     * Group de arquivos anuais que podem ser carregados sozinhos, por compartilharem um tema e serem
     * atualizados juntos pela Câmara. Cada um corresponde a um prefixo de {@link ChamberFile}.
     */
    public enum Group {
        PROPOSICOES, EVENTOS, VOTACOES;
    }

    /** Carrega só os arquivos anuais de um grupo (e recalcula os resumos se algo mudou). */
    public List<DataLoadResultDTO> executarGrupo(int ano, Group grupo, boolean forcar,
                                                 Consumer<DataLoadResultDTO> aoConcluirEtapa) {
        List<Supplier<DataLoadResultDTO>> etapas = Arrays.stream(ChamberFile.values())
                .filter(a -> a.escopo() == ChamberFile.Scope.ANO && a.name().startsWith(grupo.name()))
                .<Supplier<DataLoadResultDTO>>map(a -> () -> arquivo.executar(new LoadFileUsecase.Input(a, ano, forcar)))
                .toList();
        return comResumos(ano, forcar, new ArrayList<>(etapas), aoConcluirEtapa);
    }

    private List<DataLoadResultDTO> comResumos(int ano, boolean forcar, List<Supplier<DataLoadResultDTO>> etapas,
                                               Consumer<DataLoadResultDTO> aoConcluirEtapa) {
        List<DataLoadResultDTO> resultados = new ArrayList<>(DataLoadSteps.executar(etapas, aoConcluirEtapa));
        boolean falhou = resultados.stream().anyMatch(r -> r.situacao() == Situation.FALHOU || r.situacao() == Situation.RECUSADA);
        boolean mudou = resultados.stream().anyMatch(r -> r.situacao() == Situation.CONCLUIDA);
        if (!falhou && (mudou || forcar)) {
            resultados.addAll(DataLoadSteps.executar(List.of(() -> resumos.executar(ano)), aoConcluirEtapa));
        }
        return resultados;
    }
}
