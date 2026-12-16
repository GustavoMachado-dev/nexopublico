package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import org.springframework.stereotype.Component;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.model.UserSession;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;

/**
 * Resolves an unexpired session to its user account.
 * Renews the session when the new expiration extends its validity by more than one day.
 */
@Component
public class ValidateSessionUsecase implements Usecase<String, Optional<User>> {

    /** Maximum token length accepted for validation. */
    private static final int MAX_TOKEN_LENGTH = 100;

    /** A renewal must extend the stored expiration by more than this duration. */
    private static final Duration RENEWAL_THRESHOLD = Duration.ofDays(1);

    private final SessionPort sessions;
    private final UserPort users;

    /** Uses the session port for validation and the account port to retrieve the user. */
    public ValidateSessionUsecase(SessionPort sessions, UserPort users) {
        this.sessions = sessions;
        this.users = users;
    }

    /** Looks up the token hash and resolves the account only for an active session. */
    @Override
    public Optional<User> execute(String token) {
        if (token == null || token.isBlank() || token.length() > MAX_TOKEN_LENGTH) {
            return Optional.empty();
        }

        byte[] hash = VerificationCode.hashToken(token);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);

        return (
            sessions.find(hash)
            .filter(s -> s.expiresAt().isAfter(now))
            .flatMap(session -> {
                renewIfNeeded(hash, session, now);

                return users.byId(session.userId())
                    .map(UserPort.WithPassword::user);
            })
        );
    }

    /** Compares the stored expiration with a new validity period measured from now. */
    private void renewIfNeeded(byte[] hash, UserSession session, OffsetDateTime now) {
        OffsetDateTime newValidity = now.plus(AccountSessions.VALIDITY);
        Duration extension = Duration.between(
            session.expiresAt(),
            newValidity
        );

        if (extension.compareTo(RENEWAL_THRESHOLD) > 0) {
            sessions.renew(hash, newValidity);
        }
    }
}
