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

    public record Input(String email, String senha, String ipKey, String userAgent) {}

    private final UserPort users;
    private final PasswordHashPort hash;
    private final PasswordAttemptPort tentativas;
    private final AccountSessions sessoes;
    private volatile String dummyHash;

    public SignInUsecase(UserPort users, PasswordHashPort hash, PasswordAttemptPort tentativas, AccountSessions sessoes) {
        this.users = users;
        this.hash = hash;
        this.tentativas = tentativas;
        this.sessoes = sessoes;
    }

    @Override
    public AccountSessions.OpenSession execute(Input p) {
        String ip = p.ipKey() == null ? "desconhecido" : p.ipKey();
        OffsetDateTime desde = OffsetDateTime.now(ZoneOffset.UTC).minus(WINDOW);
        if (tentativas.forIpSince(ip, desde) >= PER_IP) throw limite();

        Optional<UserPort.WithPassword> account = NormalizedEmail.from(p.email()).map(NormalizedEmail::chave).flatMap(users::byEmail);
        if (account.isPresent() && tentativas.ofUserSince(account.get().usuario().id(), desde) >= PER_ACCOUNT) throw limite();

        String senha = p.senha() == null ? "" : p.senha();
        boolean matches = account.isPresent() ? hash.matches(senha, account.get().passwordHash()) : dummyMatches(senha);
        if (!matches) {
            tentativas.register(account.map(c -> c.usuario().id()).orElse(null), ip);
            throw new InvalidCredentialsException();
        }
        long id = account.get().usuario().id();
        users.recordSignIn(id);
        tentativas.clearForUser(id);
        return sessoes.open(account.get().usuario(), p.userAgent());
    }

    /** Mesmo custo de uma conferência real, para conta inexistente; o resultado é sempre falso. */
    private boolean dummyMatches(String senha) {
        if (dummyHash == null) dummyHash = hash.generate("senha-ficticia-para-igualar-o-tempo");
        hash.matches(senha, dummyHash);
        return false;
    }

    private static LimitExceededException limite() {
        return new LimitExceededException("Muitas tentativas. Tente novamente mais tarde ou recupere a senha.", 900);
    }
}
