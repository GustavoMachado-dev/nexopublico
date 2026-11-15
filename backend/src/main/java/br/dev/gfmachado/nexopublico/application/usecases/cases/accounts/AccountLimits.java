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
 * Limites contra abuso dos envios de código (docs/spec-contas-ia-infra.md, 2.5), em memória como os demais
 * contadores por IP: por e-mail, 5 por hora com intervalo mínimo entre dois (60 s por padrão); por IP, 20 por hora; cadastros por
 * IP, 5 por dia. Impedem usar o site para encher a caixa de terceiros. As tentativas de senha ficam no banco
 * (PasswordAttemptPort), porque precisam sobreviver a reinícios.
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
        this.interval = parameters.intervaloCodigos();
    }

    private static Cache<String, Deque<Instant>> window(Duration d) {
        return Caffeine.newBuilder().expireAfterAccess(d).maximumSize(100_000).build();
    }

    /** Confere e conta um envio de código para o e-mail (chave) a partir do IP (chave); 429 se passar do limite. */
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

    /** Confere e conta um cadastro a partir do IP; 429 acima de {@value #CADASTROS_POR_IP_DIA} por dia. */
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
