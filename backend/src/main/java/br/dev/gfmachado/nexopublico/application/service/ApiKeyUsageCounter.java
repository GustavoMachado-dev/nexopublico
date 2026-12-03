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

/*
 * Counts requests by API key and UTC day for the account usage page.
 * Registration updates memory. A scheduled flush persists counts in batches.
 * Unpersisted counts can be lost if the process stops.
 */
@Component
public class ApiKeyUsageCounter {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyUsageCounter.class);

    /* Identifies an API key and the UTC day when its requests occurred. */
    private record Bucket(
        long keyId,
        LocalDate day
    ) {}

    private final ApiKeyUsagePort port;
    private final ConcurrentHashMap<Bucket, LongAdder> accumulated = new ConcurrentHashMap<>();

    /* Uses the supplied port to persist request counts. */
    public ApiKeyUsageCounter(ApiKeyUsagePort port) {
        this.port = port;
    }

    /* Records one authenticated request for the current UTC day in memory. */
    public void register(long keyId) {
        accumulated.computeIfAbsent(new Bucket(keyId, LocalDate.now(ZoneOffset.UTC)), k -> new LongAdder()).increment();
    }

    /* Persists pending counts in a batch and requeues them after a failed write. */
    @Scheduled(
        fixedDelayString = "${nexopublico.uso.flush-intervalo:60s}",
        initialDelayString = "60s"
    )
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