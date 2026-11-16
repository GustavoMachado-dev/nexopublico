package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.PendingRegistrationPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Second registration step: checks the pending registration's code, creates the account and opens the session. Wrong
 * code, expired or with {@value AccountCodes#ATTEMPTS} attempts: 400, always with the same message.
 */
@Component
public class ConfirmRegistrationUsecase implements Usecase<ConfirmRegistrationUsecase.Input, AccountSessions.OpenSession> {

    public record Input(String email, String code, String userAgent) {}

    private final PendingRegistrationPort pendingCount;
    private final UserPort users;
    private final AccountSessions sessions;
    private final AccountParameters parameters;

    public ConfirmRegistrationUsecase(PendingRegistrationPort pendingCount, UserPort users, AccountSessions sessions,
                                    AccountParameters parameters) {
        this.pendingCount = pendingCount;
        this.users = users;
        this.sessions = sessions;
        this.parameters = parameters;
    }

    @Override
    public AccountSessions.OpenSession execute(Input p) {
        String key = NormalizedEmail.from(p.email()).map(NormalizedEmail::key).orElseThrow(InvalidCodeException::new);
        PendingRegistrationPort.Pending pending = pendingCount.find(key)
                .filter(x -> x.expiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC)))
                .orElseThrow(InvalidCodeException::new);
        if (pending.attempts() >= AccountCodes.ATTEMPTS) throw new InvalidCodeException();
        if (!VerificationCode.matches(pending.codeHash(), parameters.codesSecret(), VerificationPurpose.CADASTRO, key, p.code())) {
            pendingCount.countAttempt(key);
            throw new InvalidCodeException();
        }
        pendingCount.delete(key);
        long id = users.create(pending.email(), pending.passwordHash(), pending.profile(), pending.acceptanceVersion(),
                pending.acceptedAt()).orElseThrow(InvalidCodeException::new);
        User user = users.byId(id).orElseThrow().user();
        return sessions.open(user, p.userAgent());
    }
}
