package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/** Sends the password recovery code if the e-mail has an account; the response is the same if it does not. */
@Component
public class StartPasswordRecoveryUsecase implements Usecase<StartPasswordRecoveryUsecase.Input, Void> {

    public record Input(String email, String ipKey) {}

    private final UserPort users;
    private final AccountCodes codes;
    private final AccountLimits limits;
    private final AccountMail mail;

    public StartPasswordRecoveryUsecase(UserPort users, AccountCodes codes, AccountLimits limits, AccountMail mail) {
        this.users = users;
        this.codes = codes;
        this.limits = limits;
        this.mail = mail;
    }

    @Override
    public Void execute(Input p) {
        String key = NormalizedEmail.from(p.email()).map(NormalizedEmail::key)
                .orElseThrow(() -> new InvalidDataException("email", "Informe um e-mail válido."));
        limits.codeSending(key, p.ipKey());
        users.byEmail(key).ifPresent(c -> {
            var m = AccountMessages.recoveryCode(codes.issue(c.user().id(), VerificationPurpose.RECUPERACAO, null));
            mail.code("CODIGO_RECUPERACAO", c.user().id(), c.user().email(), m);
        });
        return null;
    }
}
