package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.mapping.AllowanceRawMapper;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;
import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import br.dev.gfmachado.nexopublico.core.port.SpendingSummaryPort;
import br.dev.gfmachado.nexopublico.core.rule.SpendingAssessment;
import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.AllowanceFileClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.ChamberFilesClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.DownloadedFile;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.CotaArquivoRaw;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

/**
 * Loads one year of expenses from the annual parliamentary expense allowance (CEAP) file.
 *
 * Pipeline:
 *   1. downloads the file and calculates the SHA-256; if it matches the last completed load's and the load is not
 *      forced, stops here
 *   2. opens the data load in {@code controle.carga}
 *   3. streams the CSV, converts each line (ignores leadership entries) and replaces the year in the database
 *   4. calculates each category's statistics (median, MAD, p90) in memory
 *   5. recalculates the year's summaries in the {@code leitura} schema
 *   6. completes the data load (or records the failure)
 *
 * Each write step is atomic; the data load only becomes COMPLETED after all of them.
 */
@Component
public class LoadYearExpensesUsecase implements Usecase<LoadYearExpensesUsecase.Input, DataLoadResultDTO> {

    /**
     * Carries the year and whether to load it again when the file has not changed.
     *
     * @param force reloads even if the file has not changed (e.g. after changing the converter)
     */
    public record Input(
        int year,
        boolean force
    ) {}

    /** Name of the resource in {@code controle.carga}. */
    static final String RESOURCE = "despesas";

    private static final Logger log = LoggerFactory.getLogger(LoadYearExpensesUsecase.class);

    private final AllowanceFileClient file;
    private final DataLoadPort loads;
    private final ExpensePort expenses;
    private final SpendingSummaryPort summaries;

    /** Receives the allowance file client, the data loads, the expense store and the spending summaries. */
    public LoadYearExpensesUsecase(
        AllowanceFileClient file,
        DataLoadPort loads,
        ExpensePort expenses,
        SpendingSummaryPort summaries
    ) {
        this.file = file;
        this.loads = loads;
        this.expenses = expenses;
        this.summaries = summaries;
    }

    /**
     * Runs the pipeline above for the year. An unavailable file, or an unchanged one when the load is
     * not forced, returns without opening a data load; a rejected file returns REJECTED, and any other
     * failure marks the data load as failed and is thrown.
     */
    @Override
    public DataLoadResultDTO execute(Input input) {
        int year = input.year();
        Instant start = Instant.now();
        LocalDate referenceStart = LocalDate.of(year, 1, 1);

        // 1. download + hash
        DownloadedFile downloaded;

        try {
            downloaded = file.download(year);
        } catch (ChamberFilesClient.FileUnavailableException e) {
            log.warn(
                "Expenses of {}: file unavailable ({})",
                year,
                e.getMessage()
            );

            return DataLoadResultDTO.unavailable(
                RESOURCE,
                year,
                Duration.between(start, Instant.now())
            );
        }

        Optional<DataLoadPort.LatestDataLoad> previous = loads.lastCompleted(RESOURCE, downloaded.url());

        if (!input.force()
            && previous.isPresent()
            && Arrays.equals(previous.get().hash(), downloaded.sha256())) {
            log.info("Expenses of {}: file identical to the last data load, nothing to do", year);

            return DataLoadResultDTO.unchanged(
                RESOURCE,
                year,
                Duration.between(start, Instant.now())
            );
        }

        // 2. opens the data load
        int loadId = loads.start(
            new NewDataLoad(
                NewDataLoad.LoadSource.ANNUAL_FILE,
                RESOURCE,
                downloaded.url(),
                AllowanceRawMapper.VERSION,
                referenceStart,
                LocalDate.of(year, 12, 31),
                downloaded.sha256(),
                downloaded.path().toString()
            )
        );

        try {
            // 3. streaming read + conversion + replacement of the year
            AtomicInteger readRows = new AtomicInteger();
            AtomicInteger ignoredItems = new AtomicInteger();
            int writtenRows;

            try (Stream<CotaArquivoRaw> rows = file.read(downloaded.path())) {
                Stream<AllowanceEntry> entries = (rows
                    .peek(l -> readRows.incrementAndGet())
                    .map(AllowanceRawMapper::toEntry)
                    .flatMap(o -> {
                        if (o.isEmpty()) {
                            ignoredItems.incrementAndGet();
                        }

                        return o.stream();
                    })
                );

                // Before the commit: if the converter discarded too many entries, the year stays as it was.
                Optional<DataLoadValidation.Previous> base = previous.flatMap(
                    a -> a.forValidation(AllowanceRawMapper.VERSION)
                );

                writtenRows = expenses.replaceYear(
                    year,
                    entries,
                    loadId,
                    n -> DataLoadValidation.checkSanity(
                        readRows.get(),
                        n,
                        base
                    )
                );
            }

            // 4. statistics per category, in memory
            List<CategoryStatistics> statistics = (expenses.valuesByCategory(year)
                .entrySet()
                .stream()
                .map(e -> SpendingAssessment.calculate(e.getKey(), e.getValue()))
                .toList()
            );

            // 5. summaries
            summaries.recalculateYear(year, statistics);

            // 6. completes
            loads.complete(
                loadId,
                readRows.get(),
                writtenRows
            );

            Duration duration = Duration.between(start, Instant.now());

            log.info(
                "Expenses of {}: {} read, {} written, {} ignored in {}",
                year,
                readRows.get(),
                writtenRows,
                ignoredItems.get(),
                duration
            );

            return DataLoadResultDTO.completed(
                loadId,
                RESOURCE,
                year,
                readRows.get(),
                writtenRows,
                ignoredItems.get(),
                duration
            );
        } catch (DataLoadRejectedException e) {
            loads.reject(
                loadId,
                e.reason(),
                e.getMessage()
            );

            log.warn(
                "Expenses of {}: data load rejected ({}): {}",
                year,
                e.reason(),
                e.getMessage()
            );

            return DataLoadResultDTO.rejected(
                loadId,
                RESOURCE,
                year,
                Duration.between(start, Instant.now()),
                e
            );
        } catch (RuntimeException e) {
            loads.markFailed(loadId, e.toString());
            throw e;
        }
    }
}
