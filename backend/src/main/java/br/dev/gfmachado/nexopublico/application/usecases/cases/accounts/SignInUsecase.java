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
 * SignIn com e-mail e senha, sem código (decisão D-4). Proteções no lugar do segundo fator: até
 * {@value #POR_CONTA} senhas erradas por conta e {@value #POR_IP} por IP em {@link #WINDOW} (429 acima disso),
 * mesma mensagem para conta inexistente e senha errada, e o mesmo custo de hash nos dois casos (o tempo de
 * resposta não revela se o e-mail tem conta).
 */
@Component
public class SignInUsecase implements Usecase<SignInUsecase.Input, AccountSessions.OpenSession> {

    static final int PER_ACCOUNT = 10;
    static final int PER_IP = 30;
    static final Duration WINDOW = Duration.ofMinutes(15);

    public record Input(String email, String password, String ipKey, String userAgent) {}

    private final UserPort users;
    private final PasswordHashPort hash;
    private final PasswordAttemptPort attempts;
    private final AccountSessions sessions;
    private volatile String dummyHash;

    public SignInUsecase(UserPort users, PasswordHashPort hash, PasswordAttemptPort attempts, AccountSessions sessions) {
        this.users = users;
        this.hash = hash;
        this.attempts = attempts;
        this.sessions = sessions;
    }

    @Override
    public AccountSessions.OpenSession execute(Input p) {
        String ip = p.ipKey() == null ? "desconhecido" : p.ipKey();
        OffsetDateTime since = OffsetDateTime.now(ZoneOffset.UTC).minus(WINDOW);
        if (attempts.forIpSince(ip, since) >= PER_IP) throw limit();

        Optional<UserPort.WithPassword> account = NormalizedEmail.from(p.email()).map(NormalizedEmail::key).flatMap(users::byEmail);
        if (account.isPresent() && attempts.ofUserSince(account.get().user().id(), since) >= PER_ACCOUNT) throw limit();

        String password = p.password() == null ? "" : p.password();
        boolean matches = account.isPresent() ? hash.matches(password, account.get().passwordHash()) : dummyMatches(password);
        if (!matches) {
            attempts.register(account.map(c -> c.user().id()).orElse(null), ip);
            throw new InvalidCredentialsException();
        }
        long id = account.get().user().id();
        users.recordSignIn(id);
        attempts.clearForUser(id);
        return sessions.open(account.get().user(), p.userAgent());
    }

    /** Mesmo custo de uma conferência real, para conta inexistente; o resultado é sempre falso. */
    private boolean dummyMatches(String password) {
        if (dummyHash == null) dummyHash = hash.generate("senha-ficticia-para-igualar-o-tempo");
        hash.matches(password, dummyHash);
        return false;
    }

    private static LimitExceededException limit() {
        return new LimitExceededException("Muitas tentativas. Tente novamente mais tarde ou recupere a senha.", 900);
    }
}
