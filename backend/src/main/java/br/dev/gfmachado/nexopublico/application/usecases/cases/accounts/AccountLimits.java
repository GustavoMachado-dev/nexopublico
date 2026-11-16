package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Limits against abuse of code sending (docs/spec-contas-ia-infra.md, 2.5), in memory like the other per-IP
 * counters: per e-mail, 5 per hour with a minimum interval between two (60 s by default); per IP, 20 per hour;
 * registrations per IP, 5 per day. They prevent using the site to flood third parties' inboxes. Password attempts
 * are kept in the database (PasswordAttemptPort), because they must survive restarts.
 */
@Component
public class AccountLimits {

    static final int CODES_PER_EMAIL_HOUR = 5;
    static final int CODES_PER_IP_HOUR = 20;
    static final int REGISTRATIONS_PER_IP_DAY = 5;

    private final Duration interval;
    private final Cache<String, Deque<Instant>> byEmail = window(Duration.ofHours(1));
    private final Cache<String, Deque<Instant>> byIp = window(Duration.ofHours(1));
    private final Cache<String, Deque<Instant>> registrationsPerIp = window(Duration.ofDays(1));

    public AccountLimits(AccountParameters parameters) {
        this.interval = parameters.codesInterval();
    }

    private static Cache<String, Deque<Instant>> window(Duration d) {
        return Caffeine.newBuilder().expireAfterAccess(d).maximumSize(100_000).build();
    }

    /** Checks and counts a code sending to the e-mail (key) from the IP (key); 429 if over the limit. */
    public void codeSending(String emailKey, String ipKey) {
        Instant now = Instant.now();
        Deque<Instant> forEmail = byEmail.get(emailKey, k -> new ArrayDeque<>());
        Deque<Instant> forIp = ipKey == null ? null : byIp.get(ipKey, k -> new ArrayDeque<>());
        synchronized (this) {
            prune(forEmail, now.minus(Duration.ofHours(1)));
            if (forIp != null) prune(forIp, now.minus(Duration.ofHours(1)));
            if (!forEmail.isEmpty() && forEmail.peekLast().isAfter(now.minus(interval))) {
                throw new LimitExceededException("Aguarde para solicitar um novo código.", 60);
            }
            if (forEmail.size() >= CODES_PER_EMAIL_HOUR || (forIp != null && forIp.size() >= CODES_PER_IP_HOUR)) {
                throw new LimitExceededException("Muitas tentativas. Tente novamente mais tarde.", 3600);
            }
            forEmail.addLast(now);
            if (forIp != null) forIp.addLast(now);
        }
    }

    /** Checks and counts a registration from the IP; 429 above {@value #REGISTRATIONS_PER_IP_DAY} per day. */
    public void registration(String ipKey) {
        if (ipKey == null) return;
        Instant now = Instant.now();
        Deque<Instant> forIp = registrationsPerIp.get(ipKey, k -> new ArrayDeque<>());
        synchronized (this) {
            prune(forIp, now.minus(Duration.ofDays(1)));
            if (forIp.size() >= REGISTRATIONS_PER_IP_DAY) {
                throw new LimitExceededException("Muitas tentativas. Tente novamente mais tarde.", 86400);
            }
            forIp.addLast(now);
        }
    }

    private static void prune(Deque<Instant> queue, Instant beforeTime) {
        while (!queue.isEmpty() && queue.peekFirst().isBefore(beforeTime)) queue.pollFirst();
    }
}
