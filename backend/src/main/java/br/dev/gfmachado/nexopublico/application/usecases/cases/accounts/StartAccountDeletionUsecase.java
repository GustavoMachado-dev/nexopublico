package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/**
 * Starts an account deletion: confirms the current password and sends the deletion code to
 * the account's email. ConfirmAccountDeletionUsecase deletes the account.
 */
@Component
public class StartAccountDeletionUsecase implements Usecase<StartAccountDeletionUsecase.Input, Void> {

    /**
     * Identifies the signed-in user and carries the typed current password. The IP key
     * represents an IPv4 address or an IPv6 /64 prefix from IpAddress; it is null when unknown.
     */
    public record Input(
        long userId,
        String password,
        String ipKey
    ) {}

    private final CurrentPasswordCheck currentPassword;
    private final AccountCodes codes;
    private final AccountLimits limits;
    private final AccountMail mail;

    /** Receives the password check, code issuer, request limits and email service. */
    public StartAccountDeletionUsecase(
        CurrentPasswordCheck currentPassword,
        AccountCodes codes,
        AccountLimits limits,
        AccountMail mail
    ) {
        this.currentPassword = currentPassword;
        this.codes = codes;
        this.limits = limits;
        this.mail = mail;
    }

    /** Confirms the password before applying the code request limit and issuing the code. */
    @Override
    public Void execute(Input p) {
        User u = currentPassword.check(p.userId(), p.password());
        String key = NormalizedEmail.key(u.email());
        limits.codeSending(key, p.ipKey());

        var code = codes.issue(
            u.id(),
            VerificationPurpose.EXCLUSAO,
            null
        );

        var m = AccountMessages.deletionCode(code);

        mail.code(
            "CODIGO_EXCLUSAO",
            u.id(),
            u.email(),
            m
        );

        return null;
    }
}
