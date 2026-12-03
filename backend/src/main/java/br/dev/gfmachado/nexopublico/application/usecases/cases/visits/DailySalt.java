package br.dev.gfmachado.nexopublico.application.usecases.cases.visits;

import br.dev.gfmachado.nexopublico.core.rule.IpAddress;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Browser identifier valid only within one day: SHA-256(salt + IP + User-Agent).
 *
 * The salt (32 random bytes) exists only in memory and is replaced when the day changes; the
 * previous one is discarded. Without it, not even the system itself can link a hash to an IP or
 * to another day. Known consequence: restarting the backend replaces the salt in the middle of
 * the day, and whoever returns after that counts as another visit on that day.
 *
 * Also counts, per day, how many distinct browsers have already counted a visit from each IP
 * (IPv6 by /64), for the cap of {@link #MAX_BROWSERS_PER_IP}. The key of that count is
 * SHA-256(salt + IP), in memory only and discarded when the salt is replaced, like the salt
 * itself. See RecordVisitUsecase.
 */
@Component
class DailySalt {

    /** Distinct browsers (User-Agents) that count as a visit, per IP, per day. */
    static final int MAX_BROWSERS_PER_IP = 30;

    /** IPs tracked per day; above this, the least recent ones are dropped and start again from zero. */
    static final int MAX_TRACKED_IPS = 200_000;

    private final SecureRandom random = new SecureRandom();

    /** Browsers already counted per IP key on the current day. */
    private final Cache<String, AtomicInteger> browsersPerIp = (Caffeine.newBuilder()
        .maximumSize(MAX_TRACKED_IPS)
        .build()
    );

    /** Day of the current salt; null before the first request. */
    private LocalDate day;

    /** Salt of the current day. */
    private byte[] salt;

    /**
     * Identifies the browser and the IP of a request on the day, replacing the salt when the day
     * changes.
     *
     * @return the browser hash, the IP hash and whether the salt was just replaced (new day)
     */
    synchronized Result identify(LocalDate today, String ip, String userAgent) {
        boolean swapped = !today.equals(day);

        if (swapped) {
            day = today;
            salt = new byte[32];
            random.nextBytes(salt);
            browsersPerIp.invalidateAll();
        }

        byte[] browser = sha256(ip + "\n" + userAgent);
        String ipKey = HexFormat.of().formatHex(sha256(String.valueOf(IpAddress.key(ip))));
        return new Result(browser, ipKey, swapped);
    }

    /** Checks whether the IP can still add a new visit today. */
    boolean belowCap(String ipKey) {
        AtomicInteger n = browsersPerIp.getIfPresent(ipKey);
        return n == null || n.get() < MAX_BROWSERS_PER_IP;
    }

    /** Counts one more browser of the IP on the current day. */
    void countBrowser(String ipKey) {
        browsersPerIp.get(ipKey, k -> new AtomicInteger()).incrementAndGet();
    }

    /** SHA-256 of the current salt followed by the text in UTF-8. */
    private byte[] sha256(String text) {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            sha.update(salt);
            sha.update(text.getBytes(StandardCharsets.UTF_8));
            return sha.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponível", e);
        }
    }

    /**
     * Identifiers of a request on one day.
     *
     * @param hash SHA-256(salt + IP + User-Agent): the browser on that day
     * @param ipKey SHA-256(salt + IP), in hexadecimal: the IP on that day, for the browser cap
     * @param newSalt whether the salt was just replaced (new day)
     */
    record Result(
        byte[] hash,
        String ipKey,
        boolean newSalt
    ) {}
}
