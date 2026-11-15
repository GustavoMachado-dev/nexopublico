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

    private final AllowanceFileClient arquivo;
    private final DataLoadPort cargas;
    private final ExpensePort despesas;
    private final SpendingSummaryPort summaries;

    public LoadYearExpensesUsecase(AllowanceFileClient arquivo, DataLoadPort cargas, ExpensePort despesas,
                                      SpendingSummaryPort summaries) {
        this.arquivo = arquivo;
        this.cargas = cargas;
        this.despesas = despesas;
        this.summaries = summaries;
    }

    @Override
    public DataLoadResultDTO execute(Integer ano) {
        Instant inicio = Instant.now();
        LocalDate referenciaInicio = LocalDate.of(ano, 1, 1);

        // 1. download + hash
        DownloadedFile downloaded;
        try {
            downloaded = arquivo.download(ano);
        } catch (ChamberFilesClient.FileUnavailableException e) {
            log.warn("Despesas de {}: arquivo indisponível ({})", ano, e.getMessage());
            return DataLoadResultDTO.unavailable(RESOURCE, ano, Duration.between(inicio, Instant.now()));
        }
        Optional<DataLoadPort.LatestDataLoad> previous = cargas.lastCompleted(RESOURCE, downloaded.url());
        if (previous.isPresent() && Arrays.equals(previous.get().hash(), downloaded.sha256())) {
            log.info("Despesas de {}: arquivo idêntico à última carga, nada a fazer", ano);
            return DataLoadResultDTO.unchanged(RESOURCE, ano, Duration.between(inicio, Instant.now()));
        }

        // 2. abre a carga
        int cargaId = cargas.start(new NewDataLoad(
                NewDataLoad.LoadSource.ARQUIVO_ANUAL, RESOURCE, downloaded.url(), AllowanceRawMapper.VERSION,
                referenciaInicio, LocalDate.of(ano, 12, 31), downloaded.sha256(), downloaded.caminho().toString()));

        try {
            // 3. leitura em fluxo + conversão + substituição do ano
            AtomicInteger readRows = new AtomicInteger();
            AtomicInteger ignoredItems = new AtomicInteger();
            int writtenRows;
            try (Stream<CotaArquivoRaw> linhas = arquivo.read(downloaded.caminho())) {
                Stream<AllowanceEntry> lancamentos = linhas
                        .peek(l -> readRows.incrementAndGet())
                        .map(AllowanceRawMapper::toEntry)
                        .flatMap(o -> {
                            if (o.isEmpty()) ignoredItems.incrementAndGet();
                            return o.stream();
                        });
                // Antes do commit: se o conversor descartou lançamentos demais, o ano continua como estava.
                Optional<DataLoadValidation.Previous> base = previous.flatMap(a -> a.forValidation(AllowanceRawMapper.VERSION));
                writtenRows = despesas.replaceYear(ano, lancamentos, cargaId,
                        n -> DataLoadValidation.checkSanity(readRows.get(), n, base));
            }

            // 4. estatística por categoria, em memória
            List<CategoryStatistics> statistics = despesas.valuesByCategory(ano).entrySet().stream()
                    .map(e -> SpendingAssessment.calculate(e.getKey(), e.getValue()))
                    .toList();

            // 5. resumos
            summaries.recalculateYear(ano, statistics);

            // 6. conclui
            cargas.complete(cargaId, readRows.get(), writtenRows);
            Duration duration = Duration.between(inicio, Instant.now());
            log.info("Despesas de {}: {} lidas, {} gravadas, {} ignoradas em {}", ano, readRows.get(), writtenRows,
                    ignoredItems.get(), duration);
            return DataLoadResultDTO.completed(cargaId, RESOURCE, ano, readRows.get(), writtenRows, ignoredItems.get(), duration);
        } catch (DataLoadRejectedException e) {
            cargas.reject(cargaId, e.motivo(), e.getMessage());
            log.warn("Despesas de {}: carga recusada ({}): {}", ano, e.motivo(), e.getMessage());
            return DataLoadResultDTO.rejected(cargaId, RESOURCE, ano, Duration.between(inicio, Instant.now()), e);
        } catch (RuntimeException e) {
            cargas.markFailed(cargaId, e.toString());
            throw e;
        }
    }
}
