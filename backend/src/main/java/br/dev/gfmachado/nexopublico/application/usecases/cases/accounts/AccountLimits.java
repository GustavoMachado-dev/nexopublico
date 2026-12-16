package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.rule.IpAddress;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Applies in-memory limits to code requests, registrations and new password
 * validations according to section 2.5 of docs/spec-contas-ia-infra.md. The
 * per-IP limits also count each IPv6 /48 network as a whole. Password attempts
 * are persisted separately through PasswordAttemptPort so they survive restarts.
 */
@Component
public class AccountLimits {

    static final int CODES_PER_EMAIL_HOUR = 5;
    static final int CODES_PER_IP_HOUR = 20;
    static final int CODES_PER_NETWORK_HOUR = 60;
    static final int PASSWORD_CHECKS_PER_IP_HOUR = 20;
    static final int PASSWORD_CHECKS_PER_NETWORK_HOUR = 60;
    static final int REGISTRATIONS_PER_IP_DAY = 5;

    private static final Duration CODE_WINDOW = Duration.ofHours(1);
    private static final Duration REGISTRATION_WINDOW = Duration.ofDays(1);

    private final Duration interval;
    private final Cache<String, Deque<Instant>> byEmail = window(CODE_WINDOW);
    private final Cache<String, Deque<Instant>> byIp = window(CODE_WINDOW);
    private final Cache<String, Deque<Instant>> byNetwork = window(CODE_WINDOW);
    private final Cache<String, Deque<Instant>> passwordChecksPerIp = window(CODE_WINDOW);
    private final Cache<String, Deque<Instant>> passwordChecksPerNetwork = window(CODE_WINDOW);
    private final Cache<String, Deque<Instant>> registrationsPerIp = window(REGISTRATION_WINDOW);

    /** Uses the configured minimum interval between code requests for an email. */
    public AccountLimits(AccountParameters parameters) {
        this.interval = parameters.codesInterval();
    }

    /** Creates a bounded cache with expiration after a window of inactivity. */
    private static Cache<String, Deque<Instant>> window(Duration d) {
        return Caffeine.newBuilder()
            .expireAfterAccess(d)
            .maximumSize(100_000)
            .build();
    }

    /**
     * Checks and records a code request for the email and, when available, its IP
     * and IPv6 /48 network. The lock covers the timestamp, cache lookups, checks
     * and all updates.
     */
    public void codeSending(String emailKey, String ipKey) {
        synchronized (this) {
            Instant now = Instant.now();
            Deque<Instant> forEmail = byEmail.get(emailKey, k -> new ArrayDeque<>());
            Deque<Instant> forIp = ipKey == null
                ? null
                : byIp.get(ipKey, k -> new ArrayDeque<>());
            Deque<Instant> forNetwork = queue(byNetwork, IpAddress.networkKey(ipKey));

            Instant beforeTime = now.minus(CODE_WINDOW);
            prune(forEmail, beforeTime);
            if (forIp != null) {
                prune(forIp, beforeTime);
            }

            if (forNetwork != null) {
                prune(forNetwork, beforeTime);
            }

            checkCodeLimits(forEmail, forIp, forNetwork, now);
            forEmail.addLast(now);
            if (forIp != null) {
                forIp.addLast(now);
            }

            if (forNetwork != null) {
                forNetwork.addLast(now);
            }
        }
    }

    /**
     * Checks and records a new password validation for the IP and its IPv6 /48
     * network. Runs before the breach lookup and the hash, which cost seconds of
     * waiting and CPU, so an anonymous client cannot repeat them at will.
     * Without an IP key there is no limit, as in registration.
     */
    public void passwordCheck(String ipKey) {
        if (ipKey == null) {
            return;
        }

        synchronized (this) {
            Instant now = Instant.now();
            Deque<Instant> forIp = passwordChecksPerIp.get(ipKey, k -> new ArrayDeque<>());
            Deque<Instant> forNetwork = queue(passwordChecksPerNetwork, IpAddress.networkKey(ipKey));

            Instant beforeTime = now.minus(CODE_WINDOW);
            prune(forIp, beforeTime);
            if (forNetwork != null) {
                prune(forNetwork, beforeTime);
            }

            if (forIp.size() >= PASSWORD_CHECKS_PER_IP_HOUR
                || (forNetwork != null && forNetwork.size() >= PASSWORD_CHECKS_PER_NETWORK_HOUR)) {
                throw new LimitExceededException(
                    "Muitas tentativas. Tente novamente mais tarde.",
                    3600
                );
            }

            forIp.addLast(now);
            if (forNetwork != null) {
                forNetwork.addLast(now);
            }
        }
    }

    /** Checks and records a registration when an IP key is available. */
    public void registration(String ipKey) {
        if (ipKey == null) {
            return;
        }

        synchronized (this) {
            Instant now = Instant.now();
            Deque<Instant> forIp = registrationsPerIp.get(ipKey, k -> new ArrayDeque<>());

            prune(forIp, now.minus(REGISTRATION_WINDOW));
            if (forIp.size() >= REGISTRATIONS_PER_IP_DAY) {
                throw new LimitExceededException(
                    "Muitas tentativas. Tente novamente mais tarde.",
                    86400
                );
            }
            forIp.addLast(now);
        }
    }

    /** Checks the email cooldown before applying the hourly quotas. */
    private void checkCodeLimits(
        Deque<Instant> forEmail,
        Deque<Instant> forIp,
        Deque<Instant> forNetwork,
        Instant now
    ) {
        if (!forEmail.isEmpty() && forEmail.peekLast().isAfter(now.minus(interval))) {
            throw new LimitExceededException(
                "Aguarde para solicitar um novo código.",
                60
            );
        }

        if (forEmail.size() >= CODES_PER_EMAIL_HOUR
            || (forIp != null && forIp.size() >= CODES_PER_IP_HOUR)
            || (forNetwork != null && forNetwork.size() >= CODES_PER_NETWORK_HOUR)) {
            throw new LimitExceededException(
                "Muitas tentativas. Tente novamente mais tarde.",
                3600
            );
        }
    }

    /** Queue of the key in the cache, or null when there is no key. */
    private static Deque<Instant> queue(Cache<String, Deque<Instant>> cache, String key) {
        return key == null
            ? null
            : cache.get(key, k -> new ArrayDeque<>());
    }

    /** Removes timestamps strictly older than the start of the window. */
    private static void prune(Deque<Instant> queue, Instant beforeTime) {
        while (!queue.isEmpty() && queue.peekFirst().isBefore(beforeTime)) {
            queue.pollFirst();
        }
    }
}
