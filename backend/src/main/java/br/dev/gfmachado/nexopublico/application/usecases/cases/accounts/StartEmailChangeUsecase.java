package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/*
 * Starts an email change after checking the current password.
 * Attempts to send a confirmation code to an available address or a notice
 * to an address already linked to another account. Both paths return null.
 */
@Component
public class StartEmailChangeUsecase implements Usecase<StartEmailChangeUsecase.Input, Void> {

    /* Carries the account ID, current password, requested email and request IP key. */
    public record Input(
        long userId,
        String password,
        String newEmail,
        String ipKey
    ) {}

    private final CurrentPasswordCheck currentPassword;
    private final UserPort users;
    private final AccountCodes codes;
    private final AccountLimits limits;
    private final AccountMail mail;

    /* Receives the account, password, code, rate limit and email services. */
    public StartEmailChangeUsecase(
        CurrentPasswordCheck currentPassword,
        UserPort users,
        AccountCodes codes,
        AccountLimits limits,
        AccountMail mail
    ) {
        this.currentPassword = currentPassword;
        this.users = users;
        this.codes = codes;
        this.limits = limits;
        this.mail = mail;
    }

    /* Validates the address and applies the request limit before checking availability. */
    @Override
    public Void execute(Input p) {
        String newValue = (NormalizedEmail.from(p.newEmail())
            .orElseThrow(
                () -> new InvalidDataException(
                    "novoEmail",
                    "Informe um e-mail válido."
                )
            )
        );
        

        User u = currentPassword.check(p.userId(), p.password());
        String key = NormalizedEmail.key(newValue);

        if (key.equals(NormalizedEmail.key(u.email()))) {
            throw new InvalidDataException(
                "novoEmail",
                "Este já é o e-mail da conta."
            );
        }

        limits.codeSending(key, p.ipKey());
        
        if (users.byEmail(key).isPresent()) {
            var m = AccountMessages.emailInUse();
            mail.warning(
                "AVISO_EMAIL_EM_USO",
                null,
                newValue,
                m
            );
            return null;
        }

        var code = codes.issue(
            u.id(),
            VerificationPurpose.TROCA_EMAIL,
            newValue
        );
        
        var m = AccountMessages.emailChangeCode(code);
        
        mail.code(
            "CODIGO_TROCA_EMAIL",
            u.id(),
            newValue,
            m
        );

        return null;
    }
}