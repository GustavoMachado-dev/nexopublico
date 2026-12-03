package br.dev.gfmachado.nexopublico.application.usecases.cases.export;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Database downloads per client (IP, or /64 prefix for IPv6) in a one-hour window. The general
 * API limit counts requests, not bytes: without this quota, an IP within it could transfer
 * gigabytes per minute. In memory only, like the other per-IP counters. The window starts at the
 * client's first download.
 */
@Component
public class DownloadsPerClient {

    /** New downloads a client can make in one window. */
    static final int MAX_PER_HOUR = 15;

    /** Downloads per client key in the current window; an entry expires one hour after it is created. */
    private final Cache<String, AtomicInteger> counts = (Caffeine.newBuilder()
        .expireAfterWrite(Duration.ofHours(1))
        .maximumSize(100_000)
        .build()
    );

    /**
     * Counts a download; false if the client already reached the hourly maximum. An unknown client
     * is not limited.
     */
    public boolean count(String client) {
        if (client == null) {
            return true;
        }

        return counts.get(client, k -> new AtomicInteger()).incrementAndGet() <= MAX_PER_HOUR;
    }
}
