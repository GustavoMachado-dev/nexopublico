package br.dev.gfmachado.nexopublico.application.usecases.cases.proposals;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * New requests to the on-demand queue per client (IP, or /64 prefix for IPv6) in a one-hour
 * window. Without this limit, a single client could fill the global queue with made-up ids,
 * and other visitors' requests would wait behind theirs.
 *
 * In memory only, like the other per-IP counters: the key is not stored, and the count restarts
 * when the backend restarts. The window starts at the client's first reservation (it expires
 * one hour after it).
 */
@Component
public class RequestsPerClient {

    /** New requests a client can make in one window. */
    static final int MAX_PER_HOUR = 10;

    /** Length of the window, counted from the client's first reservation. */
    static final Duration WINDOW = Duration.ofHours(1);

    private final Cache<String, AtomicInteger> counts = Caffeine.newBuilder()
            .expireAfterWrite(WINDOW)
            .maximumSize(100_000)
            .build();

    public boolean canRequest(String client) {
        if (client == null) return true;
        AtomicInteger n = counts.getIfPresent(client);
        return n == null || n.get() < MAX_PER_HOUR;
    }

    public void register(String client) {
        if (client == null) return;
        counts.get(client, k -> new AtomicInteger()).incrementAndGet();
    }
}
