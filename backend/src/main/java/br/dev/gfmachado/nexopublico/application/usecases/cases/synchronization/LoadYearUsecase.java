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

    public record Input(int year, boolean force) {}

    private final LoadFileUsecase file;
    private final LoadYearExpensesUsecase expenses;
    private final RecalculateYearSummariesUsecase summaries;

    public LoadYearUsecase(LoadFileUsecase file, LoadYearExpensesUsecase expenses,
                              RecalculateYearSummariesUsecase summaries) {
        this.file = file;
        this.expenses = expenses;
        this.summaries = summaries;
    }

    @Override
    public List<DataLoadResultDTO> execute(Input input) {
        return execute(input, r -> {});
    }

    /** @param onStepCompleted chamado a cada etapa concluída, para o acompanhamento ao vivo (ver {@link DataLoadSteps}). */
    public List<DataLoadResultDTO> execute(Input input, Consumer<DataLoadResultDTO> onStepCompleted) {
        List<Supplier<DataLoadResultDTO>> steps = new ArrayList<>();
        Arrays.stream(ChamberFile.values())
                .filter(a -> a.scope() == ChamberFile.Scope.ANO)
                .forEach(a -> steps.add(() -> file.execute(
                        new LoadFileUsecase.Input(a, input.year(), input.force()))));
        steps.add(() -> expenses.execute(input.year()));
        return withSummaries(input.year(), input.force(), steps, onStepCompleted);
    }

    /**
     * Group de arquivos anuais que podem ser carregados sozinhos, por compartilharem um tema e serem
     * atualizados juntos pela Câmara. Cada um corresponde a um prefixo de {@link ChamberFile}.
     */
    public enum Group {
        PROPOSICOES, EVENTOS, VOTACOES;
    }

    /** Carrega só os arquivos anuais de um grupo (e recalcula os resumos se algo mudou). */
    public List<DataLoadResultDTO> executeGroup(int year, Group group, boolean force,
                                                 Consumer<DataLoadResultDTO> onStepCompleted) {
        List<Supplier<DataLoadResultDTO>> steps = Arrays.stream(ChamberFile.values())
                .filter(a -> a.scope() == ChamberFile.Scope.ANO && a.name().startsWith(group.name()))
                .<Supplier<DataLoadResultDTO>>map(a -> () -> file.execute(new LoadFileUsecase.Input(a, year, force)))
                .toList();
        return withSummaries(year, force, new ArrayList<>(steps), onStepCompleted);
    }

    private List<DataLoadResultDTO> withSummaries(int year, boolean force, List<Supplier<DataLoadResultDTO>> steps,
                                               Consumer<DataLoadResultDTO> onStepCompleted) {
        List<DataLoadResultDTO> results = new ArrayList<>(DataLoadSteps.execute(steps, onStepCompleted));
        boolean failed = results.stream().anyMatch(r -> r.situation() == Situation.FALHOU || r.situation() == Situation.RECUSADA);
        boolean changed = results.stream().anyMatch(r -> r.situation() == Situation.CONCLUIDA);
        if (!failed && (changed || force)) {
            results.addAll(DataLoadSteps.execute(List.of(() -> summaries.execute(year)), onStepCompleted));
        }
        return results;
    }
}
