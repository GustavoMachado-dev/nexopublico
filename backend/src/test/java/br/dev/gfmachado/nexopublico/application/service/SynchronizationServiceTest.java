package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadYearUsecase;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Cache invalidation around the bulk loads, with small fakes in place of the use cases: the read caches and the edge
 * are cleared only after work that wrote data, or that failed midway.
 */
class SynchronizationServiceTest {

    private static final int YEAR = 2026;

    private final ConcurrentMapCacheManager caches = new ConcurrentMapCacheManager("deputados");
    private final AtomicInteger purges = new AtomicInteger();
    private Supplier<List<DataLoadResultDTO>> yearLoad = List::of;
    private List<DatasetExport> repaired = List.of();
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
            purges::incrementAndGet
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
    }

    private Cache cache() {
        return caches.getCache("deputados");
    }
}
