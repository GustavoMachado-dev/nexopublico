package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Reference data of a legislative term, in dependency order: legislative terms and parties (API),
 * deputies and their history, legislative bodies and composition, fronts and members (files).
 * Stops at the first failure, because the following steps depend on the previous ones.
 */
@Component
public class LoadReferenceDataUsecase implements Usecase<LoadReferenceDataUsecase.Input, List<DataLoadResultDTO>> {

    /** Carries the legislative term and whether to reload files that did not change. */
    public record Input(
        int term,
        boolean force
    ) {}

    private final SyncLegislativeTermsUsecase terms;
    private final SyncPartiesUsecase parties;
    private final LoadFileUsecase file;

    /** Receives the legislative terms sync, the parties sync and the file data load. */
    public LoadReferenceDataUsecase(
        SyncLegislativeTermsUsecase terms,
        SyncPartiesUsecase parties,
        LoadFileUsecase file
    ) {
        this.terms = terms;
        this.parties = parties;
        this.file = file;
    }

    /** Runs the steps without live tracking. */
    @Override
    public List<DataLoadResultDTO> execute(Input input) {
        return execute(input, r -> {});
    }

    /**
     * Runs the steps in dependency order, with the parties of the legislative term and of the two
     * before it.
     *
     * @param onStepCompleted called at each completed step, for live tracking (see {@link DataLoadSteps})
     */
    public List<DataLoadResultDTO> execute(Input input, Consumer<DataLoadResultDTO> onStepCompleted) {
        int l = input.term();
        List<Supplier<DataLoadResultDTO>> steps = List.of(
                () -> terms.execute(null),
                () -> parties.execute(List.of(l - 2, l - 1, l)),
                () -> file(ChamberFile.DEPUTIES, null, input.force()),
                () -> file(ChamberFile.DEPUTIES_HISTORY, null, input.force()),
                () -> file(ChamberFile.BODIES, null, input.force()),
                () -> file(ChamberFile.BODIES_DEPUTIES, l, input.force()),
                () -> file(ChamberFile.FRONTS, null, input.force()),
                () -> file(ChamberFile.FRONTS_DEPUTIES, null, input.force()));
        return DataLoadSteps.execute(steps, onStepCompleted);
    }

    /** Loads one file, with its reference (year or legislative term; null for a single file). */
    private DataLoadResultDTO file(ChamberFile a, Integer reference, boolean force) {
        return file.execute(new LoadFileUsecase.Input(a, reference, force));
    }
}
