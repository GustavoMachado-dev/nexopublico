package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import br.dev.gfmachado.nexopublico.core.rule.BrowserDescription;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Opens sessions and returns the original token for the session cookie.
 * The session store receives the token's SHA-256 hash. ValidateSessionUsecase
 * renews the expiration when the session is used.
 */
@Component
public class AccountSessions {

    /** Initial validity period for a newly opened session. */
    public static final Duration VALIDITY = Duration.ofDays(30);

    /** Carries the original token, its expiration and the signed-in user. */
    public record OpenSession(
        String token,
        OffsetDateTime expiresAt,
        User user
    ) {}

    private final SessionPort sessions;

    /** Receives the port used to persist sessions. */
    public AccountSessions(SessionPort sessions) {
        this.sessions = sessions;
    }

    /** Persists the session before returning its token to the caller. */
    OpenSession open(User user, String userAgent) {
        String token = VerificationCode.token();
        OffsetDateTime expires = OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDITY);
        var tokenHash = VerificationCode.hashToken(token);

        sessions.create(
            tokenHash,
            user.id(),
            expires,
            BrowserDescription.from(userAgent)
        );

        return new OpenSession(
            token,
            expires,
            user
        );
    }
}
