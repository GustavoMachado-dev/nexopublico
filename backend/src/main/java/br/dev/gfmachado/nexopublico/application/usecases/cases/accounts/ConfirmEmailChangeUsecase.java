package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/*
 * Confirms an email change using the code sent to the new address.
 * Attempts to notify the previous address after the update succeeds.
 */
@Component
public class ConfirmEmailChangeUsecase implements Usecase<ConfirmEmailChangeUsecase.Input, Void> {

    /* Carries the account ID and the verification code for the email change. */
    public record Input(
        long userId,
        String code
    ) {}

    private final UserPort users;
    private final AccountCodes codes;
    private final AccountMail mail;
    private final AccountParameters parameters;

    /* Receives the account store, code verifier, notification sender and account settings. */
    public ConfirmEmailChangeUsecase(
        UserPort users,
        AccountCodes codes,
        AccountMail mail,
        AccountParameters parameters
    ) {
        this.users = users;
        this.codes = codes;
        this.mail = mail;
        this.parameters = parameters;
    }

    /* Uses the address from the consumed code for the update and the notification text. */
    @Override
    public Void execute(Input p) {
        long userId = p.userId();
        
        User before = users.byId(userId)
             .orElseThrow(InvalidCodeException::new)
             .user();

        CodePort.Code c = codes.consume(
            userId,
            VerificationPurpose.TROCA_EMAIL,
            p.code()
        );
        
        var newEmail = c.datum();
        
        if (!users.changeEmail(userId, newEmail)) {
            throw new InvalidCodeException();
        }

        var m = AccountMessages.changedEmail(
            newEmail,
            parameters.privacyEmail()
        );

        mail.warning(
            "AVISO_EMAIL_TROCADO",
            userId,
            before.email(),
            m
        );

        return null;
    }
}