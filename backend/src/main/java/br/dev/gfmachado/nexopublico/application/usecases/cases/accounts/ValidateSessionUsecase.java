package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.UserSession;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * User of a session, if it exists and has not expired. The validity is renewed by use, at most once a day
 * (so as not to write on every page).
 */
@Component
public class ValidateSessionUsecase implements Usecase<String, Optional<User>> {

    private final SessionPort sessions;
    private final UserPort users;

    /* Uses the session port for validation and the account port to retrieve the user. */
    public ValidateSessionUsecase(SessionPort sessions, UserPort users) {
        this.sessions = sessions;
        this.users = users;
    }

    /* Looks up the token hash and resolves the account only for an active session. */
    @Override
    public Optional<User> execute(String token) {
        if (token == null || token.isBlank() || token.length() > 100) return Optional.empty();
        byte[] hash = VerificationCode.hashToken(token);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        Optional<UserSession> session = sessions.find(hash).filter(s -> s.expiresAt().isAfter(now));
        if (session.isEmpty()) return Optional.empty();
        OffsetDateTime newValidity = now.plus(AccountSessions.VALIDITY);
        if (Duration.between(session.get().expiresAt(), newValidity).compareTo(Duration.ofDays(1)) > 0) {
            sessions.renew(hash, newValidity);
        }
        return users.byId(session.get().userId()).map(UserPort.WithPassword::user);
    }
}