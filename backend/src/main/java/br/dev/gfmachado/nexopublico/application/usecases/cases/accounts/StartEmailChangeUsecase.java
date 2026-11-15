package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/**
 * Input de troca de e-mail: senha atual + novo e-mail; o código vai para o novo endereço (prova que é de quem
 * pediu). Se o novo e-mail já tem conta, ele recebe um aviso em vez do código, e a resposta é a mesma.
 */
@Component
public class StartEmailChangeUsecase implements Usecase<StartEmailChangeUsecase.Input, Void> {

    public record Input(long userId, String senha, String novoEmail, String ipKey) {}

    private final CurrentPasswordCheck currentPassword;
    private final UserPort users;
    private final AccountCodes codigos;
    private final AccountLimits limits;
    private final AccountMail mail;

    public StartEmailChangeUsecase(CurrentPasswordCheck currentPassword, UserPort users, AccountCodes codigos,
                                    AccountLimits limits, AccountMail mail) {
        this.currentPassword = currentPassword;
        this.users = users;
        this.codigos = codigos;
        this.limits = limits;
        this.mail = mail;
    }

    @Override
    public Void execute(Input p) {
        String newValue = NormalizedEmail.from(p.novoEmail())
                .orElseThrow(() -> new InvalidDataException("novoEmail", "Informe um e-mail válido."));
        User u = currentPassword.check(p.userId(), p.senha());
        String chave = NormalizedEmail.chave(newValue);
        if (chave.equals(NormalizedEmail.chave(u.email()))) {
            throw new InvalidDataException("novoEmail", "Este já é o e-mail da conta.");
        }
        limits.codeSending(chave, p.ipKey());
        if (users.byEmail(chave).isPresent()) {
            var m = AccountMessages.emailInUse();
            mail.aviso("AVISO_EMAIL_EM_USO", null, newValue, m);
            return null;
        }
        var m = AccountMessages.emailChangeCode(codigos.issue(u.id(), VerificationPurpose.TROCA_EMAIL, newValue));
        mail.codigo("CODIGO_TROCA_EMAIL", u.id(), newValue, m);
        return null;
    }
}
