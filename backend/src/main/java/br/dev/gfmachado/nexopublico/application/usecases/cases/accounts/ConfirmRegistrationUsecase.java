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
 * Confirms a pending registration, creates the account and opens a session.
 * Invalid codes, expired registrations and exhausted attempts use the same
 * InvalidCodeException. Every check counts one attempt, so a registration accepts at most
 * {@value AccountCodes#ATTEMPTS} checks, even under concurrent requests.
 */
@Component
public class ConfirmRegistrationUsecase implements Usecase<ConfirmRegistrationUsecase.Input, AccountSessions.OpenSession> {

    /** Carries the email, confirmation code and user agent for the new session. */
    public record Input(
        String email,
        String code,
        String userAgent
    ) {}

    private final PendingRegistrationPort pendingCount;
    private final UserPort users;
    private final AccountSessions sessions;
    private final AccountParameters parameters;

    /** Receives the registration store, user store, session opener and account settings. */
    public ConfirmRegistrationUsecase(
        PendingRegistrationPort pendingCount,
        UserPort users,
        AccountSessions sessions,
        AccountParameters parameters
    ) {
        this.pendingCount = pendingCount;
        this.users = users;
        this.sessions = sessions;
        this.parameters = parameters;
    }

    /** Claims an attempt, checks the code and creates the account after a successful match. */
    @Override
    public AccountSessions.OpenSession execute(Input p) {
        String key = (NormalizedEmail.from(p.email())
            .map(NormalizedEmail::key)
            .orElseThrow(InvalidCodeException::new)
        );

        PendingRegistrationPort.Pending pending = requireActivePending(key);

        // The attempt is claimed in the database before the check: parallel requests cannot go past the limit.
        if (!pendingCount.claimAttempt(key, AccountCodes.ATTEMPTS)) {
            throw new InvalidCodeException();
        }

        boolean matches = VerificationCode.matches(
            pending.codeHash(),
            parameters.codesSecret(),
            VerificationPurpose.CADASTRO,
            key,
            p.code()
        );
        if (!matches) {
            throw new InvalidCodeException();
        }

        pendingCount.delete(key);

        long id = users.create(
            pending.email(),
            pending.passwordHash(),
            pending.profile(),
            pending.acceptanceVersion(),
            pending.acceptedAt()
        ).orElseThrow(InvalidCodeException::new);

        User user = users.byId(id)
            .orElseThrow()
            .user();
        return sessions.open(user, p.userAgent());
    }

    /** Requires a pending registration that has not expired. */
    private PendingRegistrationPort.Pending requireActivePending(String key) {
        return pendingCount.find(key)
            .filter(
                x -> x.expiresAt().isAfter(
                    OffsetDateTime.now(ZoneOffset.UTC)
                )
            ).orElseThrow(InvalidCodeException::new);
    }
}
