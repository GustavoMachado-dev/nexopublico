package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/** Confirms the change with the code sent to the new e-mail and notifies the old address. */
@Component
public class ConfirmEmailChangeUsecase implements Usecase<ConfirmEmailChangeUsecase.Input, Void> {

    public record Input(long userId, String code) {}

    private final UserPort users;
    private final AccountCodes codes;
    private final AccountMail mail;
    private final AccountParameters parameters;

    public ConfirmEmailChangeUsecase(UserPort users, AccountCodes codes, AccountMail mail, AccountParameters parameters) {
        this.users = users;
        this.codes = codes;
        this.mail = mail;
        this.parameters = parameters;
    }

    @Override
    public Void execute(Input p) {
        User before = users.byId(p.userId()).orElseThrow(InvalidCodeException::new).user();
        CodePort.Code c = codes.consume(p.userId(), VerificationPurpose.TROCA_EMAIL, p.code());
        if (!users.changeEmail(p.userId(), c.datum())) throw new InvalidCodeException();
        var m = AccountMessages.changedEmail(c.datum(), parameters.privacyEmail());
        mail.warning("AVISO_EMAIL_TROCADO", p.userId(), before.email(), m);
        return null;
    }
}
