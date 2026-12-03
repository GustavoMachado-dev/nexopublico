package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/**
 * Deletes the account after checking the deletion code. Removing the user cascades to
 * sessions, codes and attempts. Email sending records lose their link to the user
 * (ON DELETE SET NULL) and are removed by the 90-day cleanup.
 */
@Component
public class ConfirmAccountDeletionUsecase implements Usecase<ConfirmAccountDeletionUsecase.Input, Void> {

    /** Identifies the signed-in user and carries the code received by email. */
    public record Input(
        long userId,
        String code
    ) {}

    private final AccountCodes codes;
    private final UserPort users;

    /** Receives the code checker and the account store. */
    public ConfirmAccountDeletionUsecase(AccountCodes codes, UserPort users) {
        this.codes = codes;
        this.users = users;
    }

    /** Consumes the deletion code before removing the account. */
    @Override
    public Void execute(Input p) {
        codes.consume(
            p.userId(),
            VerificationPurpose.EXCLUSAO,
            p.code()
        );

        users.remove(p.userId());

        return null;
    }
}
