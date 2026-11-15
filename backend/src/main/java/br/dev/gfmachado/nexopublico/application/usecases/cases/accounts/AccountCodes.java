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
 * Códigos de contas existentes (recuperação, troca de e-mail, exclusão): {@value VerificationCode#DIGITOS} dígitos,
 * validade de {@link #VALIDITY}, até {@value #TENTATIVAS} tentativas, uso único. O alvo do HMAC é o id do usuário.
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

    /** Gera e grava um código; devolve o código para o e-mail (não é gravado em claro). */
    String issue(long userId, VerificationPurpose purpose, String datum) {
        String code = VerificationCode.generate();
        codes.create(userId, purpose, VerificationCode.hash(parameters.codesSecret(), purpose,
                String.valueOf(userId), code), datum, OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDITY));
        return code;
    }

    /** Confere e consome o código; 400 (sempre a mesma mensagem) se errado, expirado, usado ou esgotado. */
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
