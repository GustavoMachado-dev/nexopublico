package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.exception.LimitExceededException;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordAttemptPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Signs in with an email and password as defined by decision D-4.
 * Applies failed-attempt limits per account and IP. Within those limits,
 * a missing account and an incorrect password use the same credentials error.
 * A missing account still goes through a dummy password hash check.
 */
@Component
public class SignInUsecase implements Usecase<SignInUsecase.Input, AccountSessions.OpenSession> {

    /** Failed-attempt limits per account and IP within the same time window. */
    static final int PER_ACCOUNT = 10;
    static final int PER_IP = 30;
    static final Duration WINDOW = Duration.ofMinutes(15);

    /** Carries the credentials, request IP key and session user agent. */
    public record Input(
        String email,
        String password,
        String ipKey,
        String userAgent
    ) {}

    private final UserPort users;
    private final PasswordHashPort hash;
    private final PasswordAttemptPort attempts;
    private final AccountSessions sessions;
    private volatile String dummyHash;

    /** Receives the account store, password hasher, attempt store and session opener. */
    public SignInUsecase(
        UserPort users,
        PasswordHashPort hash,
        PasswordAttemptPort attempts,
        AccountSessions sessions
    ) {
        this.users = users;
        this.hash = hash;
        this.attempts = attempts;
        this.sessions = sessions;
    }

    /** Checks the attempt limits and credentials before opening a session. */
    @Override
    public AccountSessions.OpenSession execute(Input p) {
        String ip = p.ipKey() == null ? "desconhecido" : p.ipKey();
        OffsetDateTime since = OffsetDateTime.now(ZoneOffset.UTC).minus(WINDOW);

        if (attempts.forIpSince(ip, since) >= PER_IP) {
            throw limit();
        }

        Optional<UserPort.WithPassword> account = (NormalizedEmail.from(p.email())
            .map(NormalizedEmail::key)
            .flatMap(users::byEmail)
        );

        if (account.isPresent()
            && attempts.ofUserSince(account.get().user().id(), since) >= PER_ACCOUNT) {
            throw limit();
        }

        String password = p.password() == null ? "" : p.password();
        boolean matches = account.isPresent()
            ? hash.matches(password, account.get().passwordHash())
            : dummyMatches(password);

        if (!matches) {
            attempts.register(
                account.map(c -> c.user().id()).orElse(null),
                ip
            );
            throw new InvalidCredentialsException();
        }

        var user = account.orElseThrow().user();
        long id = user.id();
        users.recordSignIn(id);
        attempts.clearForUser(id);
        return sessions.open(user, p.userAgent());
    }

    /**
     * Performs a password hash check for a missing account and always rejects it.
     * The lock protects first-time hash generation. The check runs outside it.
     */
    private boolean dummyMatches(String password) {
        if (dummyHash == null) {
            synchronized (this) {
                if (dummyHash == null) {
                    dummyHash = hash.generate("senha-ficticia-para-igualar-o-tempo");
                }
            }
        }

        hash.matches(password, dummyHash);
        return false;
    }

    /** Returns the error and retry delay for an exceeded attempt limit. */
    private static LimitExceededException limit() {
        return new LimitExceededException(
            "Muitas tentativas. Tente novamente mais tarde ou recupere a senha.",
            900
        );
    }
}
