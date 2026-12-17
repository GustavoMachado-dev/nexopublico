package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO.Situation;
import br.dev.gfmachado.nexopublico.application.mapping.AllowanceRawMapper;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import br.dev.gfmachado.nexopublico.core.port.SpendingSummaryPort;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.AllowanceFileClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.CotaArquivoRaw;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.DownloadedFile;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The expense load skips a file identical to the last completed one, unless the load is forced: a forced year load
 * must apply the expenses again, like the other annual files.
 */
class LoadYearExpensesUsecaseTest {

    private static final int YEAR = 2026;

    private static final byte[] HASH = {1, 2, 3};

    private final List<String> events = new ArrayList<>();

    private final AllowanceFileClient file = new AllowanceFileClient(null, null) {
        @Override
        public DownloadedFile download(int year) {
            return new DownloadedFile(
                "https://www.camara.leg.br/cotas/Ano-" + year + ".csv.zip",
                Path.of("Ano-" + year + ".csv.zip"),
                HASH
            );
        }

        @Override
        public Stream<CotaArquivoRaw> read(Path zip) {
            return Stream.empty();
        }
    };

    private final DataLoadPort loads = new DataLoadPort() {
        @Override
        public int start(NewDataLoad load) {
            events.add("abrir");
            return 7;
        }

        @Override
        public void complete(int loadId, int rowsRead, int rowsWritten) {
            events.add("concluir " + loadId);
        }

        @Override
        public void complete(int loadId, int rowsRead, int rowsWritten, List<String> columns, String warning) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void markFailed(int loadId, String error) {
            events.add("falhar " + loadId);
        }

        @Override
        public void reject(int loadId, DataLoadRejectedException.Reason reason, String message) {
            events.add("rejeitar " + loadId);
        }

        @Override
        public Optional<LatestDataLoad> lastCompleted(String resource, String origin) {
            return Optional.of(
                new LatestDataLoad(
                    HASH,
                    AllowanceRawMapper.VERSION,
                    null,
                    null,
                    null
                )
            );
        }
    };

    private final ExpensePort expenses = new ExpensePort() {
        @Override
        public Page<Expense> list(ExpenseCriteria criterion) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<CategorySpending> totalsByCategory(int deputyId, int year, Integer month) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Long> totalsByMonth(int deputyId, int year) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int replaceYear(int year, Stream<AllowanceEntry> entries, int loadId, IntConsumer beforeConfirming) {
            events.add("substituir " + year);
            return (int) entries.count();
        }

        @Override
        public Map<Integer, long[]> valuesByCategory(int year) {
            return Map.of();
        }
    };

    private final SpendingSummaryPort summaries = new SpendingSummaryPort() {
        @Override
        public Map<Integer, CategoryStatistics> statistics(int year) {
            throw new UnsupportedOperationException();
        }

        @Override
        public OptionalLong annualSpendingMedian(int year) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void recalculateYear(int year, Collection<CategoryStatistics> statistics) {
            events.add("resumos " + year);
        }
    };

    private final LoadYearExpensesUsecase usecase = new LoadYearExpensesUsecase(
        file,
        loads,
        expenses,
        summaries
    );

    @Test
    void unchangedFileIsSkippedWithoutForce() {
        var result = usecase.execute(new LoadYearExpensesUsecase.Input(YEAR, false));

        assertThat(result.situation()).isEqualTo(Situation.NO_CHANGES);
        assertThat(events).isEmpty();
    }

    @Test
    void forcedLoadAppliesAnUnchangedFileAgain() {
        var result = usecase.execute(new LoadYearExpensesUsecase.Input(YEAR, true));

        assertThat(result.situation()).isEqualTo(Situation.COMPLETED);
        assertThat(events).containsExactly(
            "abrir",
            "substituir 2026",
            "resumos 2026",
            "concluir 7"
        );
    }
}
