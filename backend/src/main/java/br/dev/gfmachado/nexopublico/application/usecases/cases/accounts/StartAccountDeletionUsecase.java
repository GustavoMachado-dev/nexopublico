package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/** Account deletion request: current password; the code goes to the account's e-mail. */
@Component
public class StartAccountDeletionUsecase implements Usecase<StartAccountDeletionUsecase.Input, Void> {

    public record Input(long userId, String password, String ipKey) {}

    private final CurrentPasswordCheck currentPassword;
    private final AccountCodes codes;
    private final AccountLimits limits;
    private final AccountMail mail;

    public StartAccountDeletionUsecase(CurrentPasswordCheck currentPassword, AccountCodes codes, AccountLimits limits, AccountMail mail) {
        this.currentPassword = currentPassword;
        this.codes = codes;
        this.limits = limits;
        this.mail = mail;
    }

    @Override
    public Void execute(Input p) {
        User u = currentPassword.check(p.userId(), p.password());
        limits.codeSending(NormalizedEmail.key(u.email()), p.ipKey());
        var m = AccountMessages.deletionCode(codes.issue(u.id(), VerificationPurpose.EXCLUSAO, null));
        mail.code("CODIGO_EXCLUSAO", u.id(), u.email(), m);
        return null;
    }
}
