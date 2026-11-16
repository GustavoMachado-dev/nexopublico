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
 * Session opening: random token returned once to whoever signed in; in the database, only its SHA-256. Valid for
 * {@link #VALIDITY}, renewed by use (ValidateSessionUsecase).
 */
@Component
public class AccountSessions {

    public static final Duration VALIDITY = Duration.ofDays(30);

    /** @param token Exists only here and in the cookie of whoever signed in. */
    public record OpenSession(String token, OffsetDateTime expiresAt, User user) {}

    private final SessionPort sessions;

    public AccountSessions(SessionPort sessions) {
        this.sessions = sessions;
    }

    OpenSession open(User user, String userAgent) {
        String token = VerificationCode.token();
        OffsetDateTime expires = OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDITY);
        sessions.create(VerificationCode.hashToken(token), user.id(), expires, BrowserDescription.from(userAgent));
        return new OpenSession(token, expires, user);
    }
}
