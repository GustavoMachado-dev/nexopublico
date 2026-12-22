package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.port.DataLoadMetricsPort;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadYearUsecase;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cache invalidation around the bulk loads, with small fakes in place of the use cases: the read caches and the edge
 * are cleared only after work that wrote data, or that failed midway. Every data load is reported to the metrics.
 */
class SynchronizationServiceTest {

    private static final int YEAR = 2026;

    private final ConcurrentMapCacheManager caches = new ConcurrentMapCacheManager("deputados");
    private final AtomicInteger purges = new AtomicInteger();
    private Supplier<List<DataLoadResultDTO>> yearLoad = List::of;
    private List<DatasetExport> repaired = List.of();
    private final List<String> measured = new ArrayList<>();
    private SynchronizationService synchronization;

    @BeforeEach
    void setUp() {
        LoadYearUsecase year = new LoadYearUsecase(null, null, null) {
            @Override
            public List<DataLoadResultDTO> execute(Input input, Consumer<DataLoadResultDTO> onStepCompleted) {
                return yearLoad.get();
            }
        };

        DatasetExportService exports = new DatasetExportService(null, null, null, null) {
            @Override
            public List<DatasetExport> repair() {
                return repaired;
            }

            @Override
            public List<DatasetExport> generate(int year, Set<ExportDataset> datasets) {
                return List.of();
            }
        };

        synchronization = new SynchronizationService(
            null,
            year,
            null,
            null,
            null,
            null,
            null,
            exports,
            caches,
            purges::incrementAndGet,
            new DataLoadMetricsPort() {
                @Override
                public void loadFinished(DataLoadQueue.Kind kind, List<DataLoadResultDTO> steps, Duration duration) {
                    measured.add(kind + " " + steps.size() + " passos");
                }

                @Override
                public void loadFailed(DataLoadQueue.Kind kind, Duration duration) {
                    measured.add(kind + " falhou");
                }

                @Override
                public void repairFailed(DataLoadQueue.Kind kind) {
                    throw new UnsupportedOperationException();
                }
            }
        );

        cache().put("chave", "valor");
    }

    @Test
    void exportRepairWithNothingMissingKeepsTheCaches() {
        assertThat(synchronization.repairExports()).isEmpty();

        assertThat(cache().get("chave")).isNotNull();
        assertThat(purges).hasValue(0);
    }

    @Test
    void exportRepairThatRegeneratedFilesClearsTheCaches() {
        repaired = List.of(
            new DatasetExport(
                ExportDataset.EXPENSES,
                YEAR,
                "despesas-2026.csv.gz",
                1,
                1,
                "00",
                List.of(),
                OffsetDateTime.now()
            )
        );

        synchronization.repairExports();

        assertThat(cache().get("chave")).isNull();
        assertThat(purges).hasValue(1);
    }

    @Test
    void loadWithoutNewDataKeepsTheCaches() {
        yearLoad = () -> List.of(
            DataLoadResultDTO.unchanged("proposicoes", YEAR, Duration.ZERO),
            DataLoadResultDTO.unavailable("despesas", YEAR, Duration.ZERO)
        );

        synchronization.loadYear(YEAR, false);

        assertThat(cache().get("chave")).isNotNull();
        assertThat(purges).hasValue(0);
    }

    @Test
    void loadWithNewDataClearsTheCaches() {
        yearLoad = () -> List.of(
            DataLoadResultDTO.unchanged("proposicoes", YEAR, Duration.ZERO),
            DataLoadResultDTO.completed(1, "eventos", YEAR, 10, 10, 0, Duration.ZERO)
        );

        synchronization.loadYear(YEAR, false);

        assertThat(cache().get("chave")).isNull();
        assertThat(purges).hasValue(1);
    }

    @Test
    void loadThatThrowsClearsTheCachesAndReleasesTheLock() {
        yearLoad = () -> {
            throw new IllegalStateException("falha no meio da carga");
        };

        assertThatThrownBy(() -> synchronization.loadYear(YEAR, false))
            .isInstanceOf(IllegalStateException.class);

        assertThat(cache().get("chave")).isNull();
        assertThat(purges).hasValue(1);
        assertThat(synchronization.inProgress()).isFalse();
        assertThat(measured).containsExactly("ANO falhou");
    }

    @Test
    void loadReportsItsStepsToTheMetrics() {
        yearLoad = () -> List.of(
            DataLoadResultDTO.unchanged("proposicoes", YEAR, Duration.ZERO),
            DataLoadResultDTO.completed(1, "eventos", YEAR, 10, 10, 0, Duration.ZERO)
        );

        synchronization.loadYear(YEAR, false);

        assertThat(measured).containsExactly("ANO 2 passos");
    }

    @Test
    void scheduledLoadWaitsForTheLoadInProgress() throws InterruptedException {
        CountDownLatch started = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        yearLoad = () -> {
            started.countDown();
            awaitQuietly(release);
            return List.of();
        };

        Thread repair = new Thread(() -> synchronization.loadYear(YEAR, false));
        repair.start();
        started.await();
        yearLoad = List::of;

        assertThatThrownBy(() -> synchronization.loadYear(YEAR, false))
            .isInstanceOf(SynchronizationService.DataLoadInProgressException.class);

        assertThatThrownBy(
            () -> synchronization.waitingForLock(
                Duration.ofMillis(50),
                () -> synchronization.loadYear(YEAR, false)
            )
        )
            .isInstanceOf(SynchronizationService.DataLoadInProgressException.class);

        CompletableFuture.runAsync(
            release::countDown,
            CompletableFuture.delayedExecutor(100, TimeUnit.MILLISECONDS)
        );

        List<DataLoadResultDTO> results = synchronization.waitingForLock(
            Duration.ofSeconds(30),
            () -> synchronization.loadYear(YEAR, false)
        );

        repair.join();

        assertThat(results).isEmpty();
        assertThat(synchronization.inProgress()).isFalse();
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private Cache cache() {
        return caches.getCache("deputados");
    }
}
