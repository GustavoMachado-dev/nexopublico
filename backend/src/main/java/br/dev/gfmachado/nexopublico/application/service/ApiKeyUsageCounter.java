package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.core.port.account.ApiKeyUsagePort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/**
 * Counts the requests of each API key per day (UTC), for the account usage page. {@link #register} runs on the
 * hot path (ApiKeyFilter), only incrementing an in-memory counter; {@link #flush} adds the accumulated counts
 * to the database in a batch, from time to time. A lost flush (process crash) costs, at most, the counts of the
 * last interval — acceptable for a usage panel.
 */
@Component
public class ApiKeyUsageCounter {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyUsageCounter.class);

    /** Accumulator key: the API key and the day (UTC) on which the request happened. */
    private record Bucket(long keyId, LocalDate day) {}

    private final ApiKeyUsagePort port;
    private final ConcurrentHashMap<Bucket, LongAdder> accumulated = new ConcurrentHashMap<>();

    public ApiKeyUsageCounter(ApiKeyUsagePort port) {
        this.port = port;
    }

    /** One request authenticated by key: only increments in memory (no database). */
    public void register(long keyId) {
        accumulated.computeIfAbsent(new Bucket(keyId, LocalDate.now(ZoneOffset.UTC)), k -> new LongAdder()).increment();
    }

    /** Adds the accumulated counters to the database and resets them. Scheduled; also callable directly (tests). */
    @Scheduled(fixedDelayString = "${nexopublico.uso.flush-intervalo:60s}", initialDelayString = "60s")
    public void flush() {
        if (accumulated.isEmpty()) return;
        List<ApiKeyUsagePort.Increment> batch = new ArrayList<>();
        for (Map.Entry<Bucket, LongAdder> e : accumulated.entrySet()) {
            long n = e.getValue().sumThenReset();
            if (n > 0) batch.add(new ApiKeyUsagePort.Increment(e.getKey().keyId(), e.getKey().day(), n));
            // Removes the reset bucket; if an increment arrived between sumThenReset and here, it is counted again
            // on the next flush.
            accumulated.remove(e.getKey(), e.getValue());
        }
        if (batch.isEmpty()) return;
        try {
            port.accumulate(batch);
        } catch (RuntimeException ex) {
            // Write failed: returns the counts for the next attempt, without bringing down the scheduler.
            for (ApiKeyUsagePort.Increment i : batch) {
                accumulated.computeIfAbsent(new Bucket(i.keyId(), i.day()), k -> new LongAdder()).add(i.requestCount());
            }
            log.warn("Could not write key usage now ({} batches returned): {}", batch.size(), ex.toString());
        }
    }
}
