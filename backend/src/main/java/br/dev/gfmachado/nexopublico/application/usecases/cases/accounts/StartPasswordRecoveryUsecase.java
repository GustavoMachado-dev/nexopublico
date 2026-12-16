package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/**
 * Starts password recovery for an email address.
 * When an account exists, attempts to send a code to its stored address.
 * Both lookup outcomes return null on completion.
 */
@Component
public class StartPasswordRecoveryUsecase implements Usecase<StartPasswordRecoveryUsecase.Input, Void> {

    /** Carries the requested email and the request IP key. */
    public record Input(
        String email,
        String ipKey
    ) {}

    private final UserPort users;
    private final AccountCodes codes;
    private final AccountLimits limits;
    private final AccountMail mail;

    /** Receives the account store, code issuer, request limiter and mail sender. */
    public StartPasswordRecoveryUsecase(
        UserPort users,
        AccountCodes codes,
        AccountLimits limits,
        AccountMail mail
    ) {
        this.users = users;
        this.codes = codes;
        this.limits = limits;
        this.mail = mail;
    }

    /** Applies the code request limit before looking up the account. */
    @Override
    public Void execute(Input p) {
        String key = (NormalizedEmail.from(p.email())
            .map(NormalizedEmail::key)
            .orElseThrow(
                () -> new InvalidDataException(
                    "email",
                    "Informe um e-mail válido."
                )
            )
        );

        limits.codeSending(key, p.ipKey());
        users.byEmail(key).ifPresent(c -> {
            var user = c.user();
            var code = codes.issue(
                user.id(),
                VerificationPurpose.RECUPERACAO,
                null
            );
            var m = AccountMessages.recoveryCode(code);

            mail.code(
                "CODIGO_RECUPERACAO",
                user.id(),
                user.email(),
                m
            );
        });

        return null;
    }
}
