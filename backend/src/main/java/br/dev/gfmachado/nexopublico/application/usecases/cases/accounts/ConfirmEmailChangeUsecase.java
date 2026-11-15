package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/** Confirma a troca com o código enviado ao novo e-mail e avisa o endereço antigo. */
@Component
public class ConfirmEmailChangeUsecase implements Usecase<ConfirmEmailChangeUsecase.Input, Void> {

    public record Input(long userId, String codigo) {}

    private final UserPort users;
    private final AccountCodes codigos;
    private final AccountMail mail;
    private final AccountParameters parameters;

    public ConfirmEmailChangeUsecase(UserPort users, AccountCodes codigos, AccountMail mail, AccountParameters parameters) {
        this.users = users;
        this.codigos = codigos;
        this.mail = mail;
        this.parameters = parameters;
    }

    @Override
    public Void execute(Input p) {
        User before = users.byId(p.userId()).orElseThrow(InvalidCodeException::new).usuario();
        CodePort.Code c = codigos.consume(p.userId(), VerificationPurpose.TROCA_EMAIL, p.codigo());
        if (!users.changeEmail(p.userId(), c.datum())) throw new InvalidCodeException();
        var m = AccountMessages.changedEmail(c.datum(), parameters.privacyEmail());
        mail.aviso("AVISO_EMAIL_TROCADO", p.userId(), before.email(), m);
        return null;
    }
}
