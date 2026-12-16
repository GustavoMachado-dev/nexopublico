package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.Visits;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class VisitCounterTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 12);

    /** Keeps the batches it receives; fails the next {@code failures} writes. */
    static class Store implements VisitPort {
        final List<Increment> written = new ArrayList<>();
        int failures;

        @Override public void accumulate(List<Increment> batch) {
            if (failures > 0) {
                failures--;
                throw new IllegalStateException("banco fora do ar");
            }
            written.addAll(batch);
        }

        @Override public boolean newBrowser(LocalDate day, byte[] hash) { return true; }
        @Override public Visits counts(LocalDate today) { return null; }
        @Override public void recordOrigin(LocalDate day, String kind, String origin, int originsCap) {}
        @Override public List<OriginsAndAccesses.Origin> origins(LocalDate start, LocalDate end, int min) { return List.of(); }
        @Override public void deleteHashesBefore(LocalDate day) {}
    }

    private final Store store = new Store();
    private final VisitCounter counter = new VisitCounter(store);

    @Test
    void flushWritesOneIncrementPerDay() {
        counter.register(TODAY, true);
        counter.register(TODAY, false);
        counter.register(TODAY, false);
        counter.register(TODAY.minusDays(1), true);

        counter.flush();

        assertThat(store.written).containsExactlyInAnyOrder(
                new VisitPort.Increment(TODAY, 1, 3),
                new VisitPort.Increment(TODAY.minusDays(1), 1, 1)
        );
    }

    @Test
    void nothingPendingWritesNothing() {
        counter.flush();
        counter.register(TODAY, false);
        counter.flush();
        counter.flush();

        assertThat(store.written).containsExactly(new VisitPort.Increment(TODAY, 0, 1));
    }

    @Test
    void failedWriteKeepsCountsForTheNextFlush() {
        store.failures = 1;
        counter.register(TODAY, true);
        counter.flush();

        assertThat(store.written).isEmpty();

        // Counts registered after the failure join the ones returned to memory.
        counter.register(TODAY, false);
        counter.flush();

        assertThat(store.written).containsExactly(new VisitPort.Increment(TODAY, 1, 2));
    }

    @Test
    void concurrentPageViewsAreAllCounted() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(8);
        for (int i = 0; i < 8_000; i++) {
            boolean newVisit = i % 4 == 0;
            pool.submit(() -> counter.register(TODAY, newVisit));
            if (i % 1_000 == 0) {
                pool.submit(counter::flush);
            }
        }
        pool.shutdown();
        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        counter.flush();

        long visits = store.written.stream().mapToLong(VisitPort.Increment::visits).sum();
        long pages = store.written.stream().mapToLong(VisitPort.Increment::pages).sum();
        assertThat(visits).isEqualTo(2_000);
        assertThat(pages).isEqualTo(8_000);
    }
}
