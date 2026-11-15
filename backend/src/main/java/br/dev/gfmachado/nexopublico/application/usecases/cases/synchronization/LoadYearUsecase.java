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
    private final RecalculateYearSummariesUsecase summaries;

    public LoadYearUsecase(LoadFileUsecase arquivo, LoadYearExpensesUsecase despesas,
                              RecalculateYearSummariesUsecase summaries) {
        this.arquivo = arquivo;
        this.despesas = despesas;
        this.summaries = summaries;
    }

    @Override
    public List<DataLoadResultDTO> execute(Input pedido) {
        return execute(pedido, r -> {});
    }

    /** @param onStepCompleted chamado a cada etapa concluída, para o acompanhamento ao vivo (ver {@link DataLoadSteps}). */
    public List<DataLoadResultDTO> execute(Input pedido, Consumer<DataLoadResultDTO> onStepCompleted) {
        List<Supplier<DataLoadResultDTO>> etapas = new ArrayList<>();
        Arrays.stream(ChamberFile.values())
                .filter(a -> a.scope() == ChamberFile.Scope.ANO)
                .forEach(a -> etapas.add(() -> arquivo.execute(
                        new LoadFileUsecase.Input(a, pedido.ano(), pedido.forcar()))));
        etapas.add(() -> despesas.execute(pedido.ano()));
        return withSummaries(pedido.ano(), pedido.forcar(), etapas, onStepCompleted);
    }

    /**
     * Group de arquivos anuais que podem ser carregados sozinhos, por compartilharem um tema e serem
     * atualizados juntos pela Câmara. Cada um corresponde a um prefixo de {@link ChamberFile}.
     */
    public enum Group {
        PROPOSICOES, EVENTOS, VOTACOES;
    }

    /** Carrega só os arquivos anuais de um grupo (e recalcula os resumos se algo mudou). */
    public List<DataLoadResultDTO> executeGroup(int ano, Group grupo, boolean forcar,
                                                 Consumer<DataLoadResultDTO> onStepCompleted) {
        List<Supplier<DataLoadResultDTO>> etapas = Arrays.stream(ChamberFile.values())
                .filter(a -> a.scope() == ChamberFile.Scope.ANO && a.name().startsWith(grupo.name()))
                .<Supplier<DataLoadResultDTO>>map(a -> () -> arquivo.execute(new LoadFileUsecase.Input(a, ano, forcar)))
                .toList();
        return withSummaries(ano, forcar, new ArrayList<>(etapas), onStepCompleted);
    }

    private List<DataLoadResultDTO> withSummaries(int ano, boolean forcar, List<Supplier<DataLoadResultDTO>> etapas,
                                               Consumer<DataLoadResultDTO> onStepCompleted) {
        List<DataLoadResultDTO> results = new ArrayList<>(DataLoadSteps.execute(etapas, onStepCompleted));
        boolean failed = results.stream().anyMatch(r -> r.situacao() == Situation.FALHOU || r.situacao() == Situation.RECUSADA);
        boolean changed = results.stream().anyMatch(r -> r.situacao() == Situation.CONCLUIDA);
        if (!failed && (changed || forcar)) {
            results.addAll(DataLoadSteps.execute(List.of(() -> summaries.execute(ano)), onStepCompleted));
        }
        return results;
    }
}
