package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/** Envia o código de recuperação de senha se o e-mail tem conta; a resposta é a mesma se não tiver. */
@Component
public class StartPasswordRecoveryUsecase implements Usecase<StartPasswordRecoveryUsecase.Input, Void> {

    public record Input(String email, String ipKey) {}

    private final UserPort users;
    private final AccountCodes codigos;
    private final AccountLimits limits;
    private final AccountMail mail;

    public StartPasswordRecoveryUsecase(UserPort users, AccountCodes codigos, AccountLimits limits, AccountMail mail) {
        this.users = users;
        this.codigos = codigos;
        this.limits = limits;
        this.mail = mail;
    }

    @Override
    public Void execute(Input p) {
        String chave = NormalizedEmail.from(p.email()).map(NormalizedEmail::chave)
                .orElseThrow(() -> new InvalidDataException("email", "Informe um e-mail válido."));
        limits.codeSending(chave, p.ipKey());
        users.byEmail(chave).ifPresent(c -> {
            var m = AccountMessages.recoveryCode(codigos.issue(c.usuario().id(), VerificationPurpose.RECUPERACAO, null));
            mail.codigo("CODIGO_RECUPERACAO", c.usuario().id(), c.usuario().email(), m);
        });
        return null;
    }
}
