package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/**
 * E-mail change request: current password + new e-mail; the code goes to the new address (proving it belongs to the
 * requester). If the new e-mail already has an account, it receives a notice instead of the code, and the response
 * is the same.
 */
@Component
public class StartEmailChangeUsecase implements Usecase<StartEmailChangeUsecase.Input, Void> {

    public record Input(long userId, String password, String newEmail, String ipKey) {}

    private final CurrentPasswordCheck currentPassword;
    private final UserPort users;
    private final AccountCodes codes;
    private final AccountLimits limits;
    private final AccountMail mail;

    public StartEmailChangeUsecase(CurrentPasswordCheck currentPassword, UserPort users, AccountCodes codes,
                                    AccountLimits limits, AccountMail mail) {
        this.currentPassword = currentPassword;
        this.users = users;
        this.codes = codes;
        this.limits = limits;
        this.mail = mail;
    }

    @Override
    public Void execute(Input p) {
        String newValue = NormalizedEmail.from(p.newEmail())
                .orElseThrow(() -> new InvalidDataException("novoEmail", "Informe um e-mail válido."));
        User u = currentPassword.check(p.userId(), p.password());
        String key = NormalizedEmail.key(newValue);
        if (key.equals(NormalizedEmail.key(u.email()))) {
            throw new InvalidDataException("novoEmail", "Este já é o e-mail da conta.");
        }
        limits.codeSending(key, p.ipKey());
        if (users.byEmail(key).isPresent()) {
            var m = AccountMessages.emailInUse();
            mail.warning("AVISO_EMAIL_EM_USO", null, newValue, m);
            return null;
        }
        var m = AccountMessages.emailChangeCode(codes.issue(u.id(), VerificationPurpose.TROCA_EMAIL, newValue));
        mail.code("CODIGO_TROCA_EMAIL", u.id(), newValue, m);
        return null;
    }
}
