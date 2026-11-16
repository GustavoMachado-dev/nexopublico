package br.dev.gfmachado.nexopublico.infrastructure.security;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Hourly totals of the rate limit, to measure whether it rejects people who share an IP (carrier CGNAT,
 * university and company networks). The summary only has totals: the IP keys stay in memory until the end
 * of the hour and are not written.
 *
 * An hour's summary is emitted on the first request of the following hour; an hour without requests produces
 * no summary. Above {@value #MAX_KEYS} distinct addresses in an hour, the next ones are not counted as
 * addresses (the requests are still counted), and the summary reports the cutoff.
 */
final class HourlySummary {

    static final int MAX_KEYS = 100_000;
    private static final long HOUR_MILLIS = 3_600_000L;

    /**
     * @param start              Start of the hour (UTC).
     * @param siteRequests       Requests made by the site's server on behalf of a visitor.
     * @param directRequests     Requests from public API clients.
     * @param addresses          Distinct IP keys (IPv4, or /64 for IPv6).
     * @param truncatedAddresses Whether {@code addresses} stopped at {@value #MAX_KEYS}.
     */
    record Summary(Instant start, long siteRequests, long directRequests, int addresses, boolean truncatedAddresses,
                  long rejectedSite, long rejectedDirect, int rejectedAddresses) {}

    private final Consumer<Summary> output;
    private long hour = -1;
    private long siteRequests;
    private long directRequests;
    private long rejectedSite;
    private long rejectedDirect;
    private final Set<String> addresses = new HashSet<>();
    private final Set<String> rejectedItems = new HashSet<>();
    private boolean truncated;

    HourlySummary(Consumer<Summary> output) {
        this.output = output;
    }

    synchronized void register(long nowMillis, String key, boolean site, boolean rejected) {
        long thisHour = nowMillis / HOUR_MILLIS;
        if (thisHour != hour) {
            if (hour >= 0) output.accept(summary());
            reset(thisHour);
        }
        if (site) siteRequests++; else directRequests++;
        if (addresses.size() < MAX_KEYS) addresses.add(key); else truncated |= !addresses.contains(key);
        if (rejected) {
            if (site) rejectedSite++; else rejectedDirect++;
            if (rejectedItems.size() < MAX_KEYS) rejectedItems.add(key);
        }
    }

    private Summary summary() {
        return new Summary(Instant.ofEpochMilli(hour * HOUR_MILLIS), siteRequests, directRequests, addresses.size(),
                truncated, rejectedSite, rejectedDirect, rejectedItems.size());
    }

    private void reset(long newHour) {
        hour = newHour;
        siteRequests = directRequests = rejectedSite = rejectedDirect = 0;
        addresses.clear();
        rejectedItems.clear();
        truncated = false;
    }
}
