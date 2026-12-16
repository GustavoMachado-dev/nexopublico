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
import java.util.concurrent.ConcurrentHashMap;

/**
 * Counts requests by API key and UTC day for the account usage page.
 * Registration updates memory. A scheduled flush persists counts in batches.
 * Unpersisted counts can be lost if the process stops.
 */
@Component
public class ApiKeyUsageCounter {

    private static final Logger log = LoggerFactory.getLogger(ApiKeyUsageCounter.class);

    /** Identifies an API key and the UTC day when its requests occurred. */
    private record Bucket(
        long keyId,
        LocalDate day
    ) {}

    private final ApiKeyUsagePort port;
    private final ConcurrentHashMap<Bucket, Long> accumulated = new ConcurrentHashMap<>();

    /** Uses the supplied port to persist request counts. */
    public ApiKeyUsageCounter(ApiKeyUsagePort port) {
        this.port = port;
    }

    /** Records one authenticated request for the current UTC day in memory. */
    public void register(long keyId) {
        Bucket bucket = new Bucket(
            keyId,
            LocalDate.now(ZoneOffset.UTC)
        );
        accumulated.merge(bucket, 1L, Long::sum);
    }

    /** Persists pending counts in a batch and requeues them after a failed write. */
    @Scheduled(
        fixedDelayString = "${nexopublico.uso.flush-intervalo:60s}",
        initialDelayString = "60s"
    )
    public void flush() {
        if (accumulated.isEmpty()) {
            return;
        }

        List<ApiKeyUsagePort.Increment> batch = drainBatch();
        if (batch.isEmpty()) {
            return;
        }

        try {
            port.accumulate(batch);
        } catch (RuntimeException ex) {
            restoreBatch(batch);
            log.warn(
                "Could not write key usage now ({} batches returned): {}",
                batch.size(),
                ex.toString()
            );
        }
    }

    /**
     * Removes each bucket's total atomically. A merge after the removal starts
     * a new total for a later flush.
     */
    private List<ApiKeyUsagePort.Increment> drainBatch() {
        List<ApiKeyUsagePort.Increment> batch = new ArrayList<>();
        for (Bucket bucket : accumulated.keySet()) {
            Long n = accumulated.remove(bucket);
            if (n != null && n > 0) {
                batch.add(
                    new ApiKeyUsagePort.Increment(
                        bucket.keyId(),
                        bucket.day(),
                        n.longValue()
                    )
                );
            }
        }
        return batch;
    }

    /** Merges the failed batch with any counts registered since the drain. */
    private void restoreBatch(List<ApiKeyUsagePort.Increment> batch) {
        for (ApiKeyUsagePort.Increment i : batch) {
            Bucket bucket = new Bucket(
                i.keyId(),
                i.day()
            );
            long n = i.requestCount();
            accumulated.merge(bucket, n, Long::sum);
        }
    }
}
