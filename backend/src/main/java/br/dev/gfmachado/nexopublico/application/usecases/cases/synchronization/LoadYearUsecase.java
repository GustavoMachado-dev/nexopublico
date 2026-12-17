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
 * All the files of a year (proposals, events, voting events), the expenses and, if anything
 * changed, the summaries. Assumes the reference data is loaded (deputies, legislative bodies).
 * Stops at the first failure.
 *
 * Since the Chamber regenerates the current year's files daily, running this data load every day
 * is the synchronization: unchanged files are skipped by their hash.
 */
@Component
public class LoadYearUsecase implements Usecase<LoadYearUsecase.Input, List<DataLoadResultDTO>> {

    /** Carries the year and whether to reload files that did not change. */
    public record Input(
        int year,
        boolean force
    ) {}

    private final LoadFileUsecase file;
    private final LoadYearExpensesUsecase expenses;
    private final RecalculateYearSummariesUsecase summaries;

    /** Receives the file data load, the expense data load and the summaries recalculation. */
    public LoadYearUsecase(
        LoadFileUsecase file,
        LoadYearExpensesUsecase expenses,
        RecalculateYearSummariesUsecase summaries
    ) {
        this.file = file;
        this.expenses = expenses;
        this.summaries = summaries;
    }

    /** Runs the steps without live tracking. */
    @Override
    public List<DataLoadResultDTO> execute(Input input) {
        return execute(input, r -> {});
    }

    /**
     * Loads the year's files, in the order of {@link ChamberFile}, then the expenses.
     *
     * @param onStepCompleted called at each completed step, for live tracking (see {@link DataLoadSteps})
     */
    public List<DataLoadResultDTO> execute(Input input, Consumer<DataLoadResultDTO> onStepCompleted) {
        List<Supplier<DataLoadResultDTO>> steps = new ArrayList<>();

        Arrays.stream(ChamberFile.values())
            .filter(a -> a.scope() == ChamberFile.Scope.YEAR)
            .forEach(
                a -> steps.add(
                    () -> file.execute(
                        new LoadFileUsecase.Input(
                            a,
                            input.year(),
                            input.force()
                        )
                    )
                )
            );

        steps.add(
            () -> expenses.execute(
                new LoadYearExpensesUsecase.Input(
                    input.year(),
                    input.force()
                )
            )
        );

        return withSummaries(
            input.year(),
            input.force(),
            steps,
            onStepCompleted
        );
    }

    /**
     * Group of annual files that can be loaded on their own, because they share a subject and are
     * updated together by the Chamber. Each one corresponds to a prefix of {@link ChamberFile}.
     */
    public enum Group {

        /** Legislative proposals, their authors, topics and processing steps. */
        PROPOSALS,

        /** Events, their legislative bodies and attendance. */
        EVENTS,

        /** Voting events, votes, guidance, items voted and affected proposals. */
        VOTING_EVENTS;
    }

    /** Loads only the annual files of a group (and recalculates the summaries if anything changed). */
    public List<DataLoadResultDTO> executeGroup(
        int year,
        Group group,
        boolean force,
        Consumer<DataLoadResultDTO> onStepCompleted
    ) {
        List<Supplier<DataLoadResultDTO>> steps = (Arrays.stream(ChamberFile.values())
            .filter(a -> a.scope() == ChamberFile.Scope.YEAR && a.name().startsWith(group.name()))
            .<Supplier<DataLoadResultDTO>>map(
                a -> () -> file.execute(new LoadFileUsecase.Input(a, year, force))
            )
            .toList()
        );

        return withSummaries(
            year,
            force,
            new ArrayList<>(steps),
            onStepCompleted
        );
    }

    /**
     * Runs the steps and, when none failed or was rejected and something changed (or the load is
     * forced), recalculates the year's summaries as one more step.
     */
    private List<DataLoadResultDTO> withSummaries(
        int year,
        boolean force,
        List<Supplier<DataLoadResultDTO>> steps,
        Consumer<DataLoadResultDTO> onStepCompleted
    ) {
        List<DataLoadResultDTO> results = new ArrayList<>(DataLoadSteps.execute(steps, onStepCompleted));

        boolean failed = (results
            .stream()
            .anyMatch(r -> r.situation() == Situation.FAILED || r.situation() == Situation.REJECTED)
        );

        boolean changed = results.stream().anyMatch(r -> r.situation() == Situation.COMPLETED);

        if (!failed && (changed || force)) {
            results.addAll(
                DataLoadSteps.execute(
                    List.of(() -> summaries.execute(year)),
                    onStepCompleted
                )
            );
        }

        return results;
    }
}
