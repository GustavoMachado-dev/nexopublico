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
 * Codes for existing accounts (recovery, e-mail change, deletion): {@value VerificationCode#DIGITS} digits,
 * valid for {@link #VALIDITY}, up to {@value #ATTEMPTS} attempts, single use. The HMAC target is the user id.
 */
@Component
public class AccountCodes {

    public static final Duration VALIDITY = Duration.ofMinutes(10);
    public static final int ATTEMPTS = 5;

    private final CodePort codes;
    private final AccountParameters parameters;

    public AccountCodes(CodePort codes, AccountParameters parameters) {
        this.codes = codes;
        this.parameters = parameters;
    }

    /** Generates and stores a code; returns the code for the e-mail (it is not stored in plain text). */
    String issue(long userId, VerificationPurpose purpose, String datum) {
        String code = VerificationCode.generate();
        codes.create(userId, purpose, VerificationCode.hash(parameters.codesSecret(), purpose,
                String.valueOf(userId), code), datum, OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDITY));
        return code;
    }

    /** Checks and consumes the code; 400 (always the same message) if wrong, expired, used or exhausted. */
    CodePort.Code consume(long userId, VerificationPurpose purpose, String typed) {
        CodePort.Code c = codes.inEffect(userId, purpose, OffsetDateTime.now(ZoneOffset.UTC))
                .orElseThrow(InvalidCodeException::new);
        if (c.attempts() >= ATTEMPTS) throw new InvalidCodeException();
        if (!VerificationCode.matches(c.codeHash(), parameters.codesSecret(), purpose, String.valueOf(userId), typed)) {
            codes.countAttempt(c.id());
            throw new InvalidCodeException();
        }
        codes.use(c.id());
        return c;
    }
}
