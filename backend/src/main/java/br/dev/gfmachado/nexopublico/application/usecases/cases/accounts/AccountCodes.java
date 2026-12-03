package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Issues and consumes the verification codes of existing accounts: password recovery,
 * email change and deletion. A code has {@value VerificationCode#DIGITS} digits, is valid
 * for {@link #VALIDITY}, accepts up to {@value #ATTEMPTS} attempts and is used once.
 * The HMAC target is the user id.
 */
@Component
public class AccountCodes {

    /** Validity of a code, counted from its issue. */
    public static final Duration VALIDITY = Duration.ofMinutes(10);

    /** Wrong attempts after which the code is no longer accepted. */
    public static final int ATTEMPTS = 5;

    private final CodePort codes;
    private final AccountParameters parameters;

    /** Receives the code store and the account settings with the HMAC secret. */
    public AccountCodes(CodePort codes, AccountParameters parameters) {
        this.codes = codes;
        this.parameters = parameters;
    }

    /**
     * Generates and stores a code for the user and purpose. Only the code's HMAC is stored,
     * never the plain code.
     *
     * @param datum value bound to the code, such as the new address of an email change; may be null
     * @return the plain code, to be sent by email
     */
    String issue(long userId, VerificationPurpose purpose, String datum) {
        String code = VerificationCode.generate();

        var codeHash = VerificationCode.hash(
            parameters.codesSecret(),
            purpose,
            String.valueOf(userId),
            code
        );

        OffsetDateTime expiresAt = OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDITY);

        codes.create(
            userId,
            purpose,
            codeHash,
            datum,
            expiresAt
        );

        return code;
    }

    /**
     * Checks and consumes the user's code for the purpose. Every check counts one attempt,
     * so a code accepts at most {@value #ATTEMPTS} checks, even under concurrent requests.
     *
     * @param typed code typed by the user
     * @return the consumed code, with the datum bound at issue
     * @throws InvalidCodeException (400, always with the same message) when the code is wrong,
     *     expired, already used or out of attempts
     */
    CodePort.Code consume(long userId, VerificationPurpose purpose, String typed) {
        CodePort.Code c = check(userId, purpose, typed);
        use(c);

        return c;
    }

    /**
     * Checks the user's code for the purpose without consuming it, for a request that still
     * has to validate other data before it acts. Every check counts one attempt, as in
     * {@link #consume}; the caller consumes the code with {@link #use} once the rest is valid.
     *
     * @param typed code typed by the user
     * @return the checked code, with the datum bound at issue
     * @throws InvalidCodeException (400, always with the same message) when the code is wrong,
     *     expired, already used or out of attempts
     */
    CodePort.Code check(long userId, VerificationPurpose purpose, String typed) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        CodePort.Code c = codes.inEffect(userId, purpose, now).orElseThrow(InvalidCodeException::new);

        // The attempt is claimed in the database before the check: parallel requests cannot go past the limit.
        if (!codes.claimAttempt(c.id(), ATTEMPTS)) {
            throw new InvalidCodeException();
        }

        boolean matches = VerificationCode.matches(
            c.codeHash(),
            parameters.codesSecret(),
            purpose,
            String.valueOf(userId),
            typed
        );

        if (!matches) {
            throw new InvalidCodeException();
        }

        return c;
    }

    /**
     * Marks a checked code as used. Only one request marks it, even when the right code
     * arrives twice at once.
     *
     * @throws InvalidCodeException (400) when another request already used the code
     */
    void use(CodePort.Code c) {
        if (!codes.use(c.id())) {
            throw new InvalidCodeException();
        }
    }
}
