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
 * Carrega um ano de despesas a partir do arquivo anual da cota parlamentar.
 *
 * Pipeline:
 *   1. baixa o arquivo e calcula o SHA-256; se for igual ao da última carga concluída, para aqui
 *   2. abre a carga em controle.carga
 *   3. lê o CSV em fluxo, converte cada linha (ignora lançamentos de lideranças) e substitui o ano no banco
 *   4. calcula a estatística de cada categoria (mediana, MAD, p90) em memória
 *   5. recalcula os resumos do ano no esquema leitura
 *   6. conclui a carga (ou registra a falha)
 *
 * Cada etapa de gravação é atômica; a carga só fica CONCLUIDA depois de todas.
 */
@Component
public class LoadYearExpensesUsecase implements Usecase<Integer, DataLoadResultDTO> {

    static final String RESOURCE = "despesas";
    private static final Logger log = LoggerFactory.getLogger(LoadYearExpensesUsecase.class);

    private final AllowanceFileClient file;
    private final DataLoadPort loads;
    private final ExpensePort expenses;
    private final SpendingSummaryPort summaries;

    public LoadYearExpensesUsecase(AllowanceFileClient file, DataLoadPort loads, ExpensePort expenses,
                                      SpendingSummaryPort summaries) {
        this.file = file;
        this.loads = loads;
        this.expenses = expenses;
        this.summaries = summaries;
    }

    @Override
    public DataLoadResultDTO execute(Integer year) {
        Instant start = Instant.now();
        LocalDate referenceStart = LocalDate.of(year, 1, 1);

        // 1. download + hash
        DownloadedFile downloaded;
        try {
            downloaded = file.download(year);
        } catch (ChamberFilesClient.FileUnavailableException e) {
            log.warn("Despesas de {}: arquivo indisponível ({})", year, e.getMessage());
            return DataLoadResultDTO.unavailable(RESOURCE, year, Duration.between(start, Instant.now()));
        }
        Optional<DataLoadPort.LatestDataLoad> previous = loads.lastCompleted(RESOURCE, downloaded.url());
        if (previous.isPresent() && Arrays.equals(previous.get().hash(), downloaded.sha256())) {
            log.info("Despesas de {}: arquivo idêntico à última carga, nada a fazer", year);
            return DataLoadResultDTO.unchanged(RESOURCE, year, Duration.between(start, Instant.now()));
        }

        // 2. abre a carga
        int loadId = loads.start(new NewDataLoad(
                NewDataLoad.LoadSource.ARQUIVO_ANUAL, RESOURCE, downloaded.url(), AllowanceRawMapper.VERSION,
                referenceStart, LocalDate.of(year, 12, 31), downloaded.sha256(), downloaded.path().toString()));

        try {
            // 3. leitura em fluxo + conversão + substituição do ano
            AtomicInteger readRows = new AtomicInteger();
            AtomicInteger ignoredItems = new AtomicInteger();
            int writtenRows;
            try (Stream<CotaArquivoRaw> rows = file.read(downloaded.path())) {
                Stream<AllowanceEntry> entries = rows
                        .peek(l -> readRows.incrementAndGet())
                        .map(AllowanceRawMapper::toEntry)
                        .flatMap(o -> {
                            if (o.isEmpty()) ignoredItems.incrementAndGet();
                            return o.stream();
                        });
                // Antes do commit: se o conversor descartou lançamentos demais, o ano continua como estava.
                Optional<DataLoadValidation.Previous> base = previous.flatMap(a -> a.forValidation(AllowanceRawMapper.VERSION));
                writtenRows = expenses.replaceYear(year, entries, loadId,
                        n -> DataLoadValidation.checkSanity(readRows.get(), n, base));
            }

            // 4. estatística por categoria, em memória
            List<CategoryStatistics> statistics = expenses.valuesByCategory(year).entrySet().stream()
                    .map(e -> SpendingAssessment.calculate(e.getKey(), e.getValue()))
                    .toList();

            // 5. resumos
            summaries.recalculateYear(year, statistics);

            // 6. conclui
            loads.complete(loadId, readRows.get(), writtenRows);
            Duration duration = Duration.between(start, Instant.now());
            log.info("Despesas de {}: {} lidas, {} gravadas, {} ignoradas em {}", year, readRows.get(), writtenRows,
                    ignoredItems.get(), duration);
            return DataLoadResultDTO.completed(loadId, RESOURCE, year, readRows.get(), writtenRows, ignoredItems.get(), duration);
        } catch (DataLoadRejectedException e) {
            loads.reject(loadId, e.reason(), e.getMessage());
            log.warn("Despesas de {}: carga recusada ({}): {}", year, e.reason(), e.getMessage());
            return DataLoadResultDTO.rejected(loadId, RESOURCE, year, Duration.between(start, Instant.now()), e);
        } catch (RuntimeException e) {
            loads.markFailed(loadId, e.toString());
            throw e;
        }
    }
}
