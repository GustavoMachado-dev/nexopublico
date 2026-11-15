package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Cadastros de uma legislatura, em ordem de dependência: legislaturas e partidos (API), deputados e seu
 * histórico, órgãos e composição, frentes e membros (arquivos). Para na primeira falha, porque as etapas
 * seguintes dependem das anteriores.
 */
@Component
public class LoadReferenceDataUsecase implements Usecase<LoadReferenceDataUsecase.Input, List<DataLoadResultDTO>> {

    public record Input(int term, boolean force) {}

    private final SyncLegislativeTermsUsecase terms;
    private final SyncPartiesUsecase parties;
    private final LoadFileUsecase file;

    public LoadReferenceDataUsecase(SyncLegislativeTermsUsecase terms, SyncPartiesUsecase parties,
                                    LoadFileUsecase file) {
        this.terms = terms;
        this.parties = parties;
        this.file = file;
    }

    @Override
    public List<DataLoadResultDTO> execute(Input input) {
        return execute(input, r -> {});
    }

    /** @param onStepCompleted chamado a cada etapa concluída, para o acompanhamento ao vivo (ver {@link DataLoadSteps}). */
    public List<DataLoadResultDTO> execute(Input input, Consumer<DataLoadResultDTO> onStepCompleted) {
        int l = input.term();
        List<Supplier<DataLoadResultDTO>> steps = List.of(
                () -> terms.execute(null),
                () -> parties.execute(List.of(l - 2, l - 1, l)),
                () -> file(ChamberFile.DEPUTADOS, null, input.force()),
                () -> file(ChamberFile.DEPUTADOS_HISTORICO, null, input.force()),
                () -> file(ChamberFile.ORGAOS, null, input.force()),
                () -> file(ChamberFile.ORGAOS_DEPUTADOS, l, input.force()),
                () -> file(ChamberFile.FRENTES, null, input.force()),
                () -> file(ChamberFile.FRENTES_DEPUTADOS, null, input.force()));
        return DataLoadSteps.execute(steps, onStepCompleted);
    }

    private DataLoadResultDTO file(ChamberFile a, Integer reference, boolean force) {
        return file.execute(new LoadFileUsecase.Input(a, reference, force));
    }
}
