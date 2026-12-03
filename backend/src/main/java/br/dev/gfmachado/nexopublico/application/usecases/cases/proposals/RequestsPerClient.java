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

    /** Requests per client key in the current window; an entry expires one window after it is created. */
    private final Cache<String, AtomicInteger> counts = (Caffeine.newBuilder()
        .expireAfterWrite(WINDOW)
        .maximumSize(100_000)
        .build()
    );

    /**
     * Reserves one of the client's requests in its window. The check and the increment are a
     * single atomic step, so concurrent requests of the same client cannot go past the quota.
     * An unknown client (null) is not counted.
     *
     * @return false when the client already used up its quota
     */
    public boolean reserve(String client) {
        if (client == null) {
            return true;
        }

        AtomicInteger n = counts.get(client, k -> new AtomicInteger());
        int before = n.getAndUpdate(c -> c < MAX_PER_HOUR ? c + 1 : c);
        return before < MAX_PER_HOUR;
    }

    /** Gives back a reservation that did not become a new request; an unknown client (null) is ignored. */
    public void release(String client) {
        if (client == null) {
            return;
        }

        AtomicInteger n = counts.getIfPresent(client);

        if (n != null) {
            n.updateAndGet(c -> c > 0 ? c - 1 : 0);
        }
    }
}
