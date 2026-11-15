package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/** Input de exclusão da conta: senha atual; o código vai para o e-mail da conta. */
@Component
public class StartAccountDeletionUsecase implements Usecase<StartAccountDeletionUsecase.Input, Void> {

    public record Input(long userId, String senha, String ipKey) {}

    private final CurrentPasswordCheck currentPassword;
    private final AccountCodes codigos;
    private final AccountLimits limits;
    private final AccountMail mail;

    public StartAccountDeletionUsecase(CurrentPasswordCheck currentPassword, AccountCodes codigos, AccountLimits limits, AccountMail mail) {
        this.currentPassword = currentPassword;
        this.codigos = codigos;
        this.limits = limits;
        this.mail = mail;
    }

    @Override
    public Void execute(Input p) {
        User u = currentPassword.check(p.userId(), p.senha());
        limits.codeSending(NormalizedEmail.chave(u.email()), p.ipKey());
        var m = AccountMessages.deletionCode(codigos.issue(u.id(), VerificationPurpose.EXCLUSAO, null));
        mail.codigo("CODIGO_EXCLUSAO", u.id(), u.email(), m);
        return null;
    }
}
