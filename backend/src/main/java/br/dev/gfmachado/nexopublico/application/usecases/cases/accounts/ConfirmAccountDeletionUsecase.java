package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/**
 * Deletes the account with the code: removes the user and, in cascade, sessions, codes and attempts. The e-mail
 * sending records lose their link to the user (ON DELETE SET NULL) and are removed by the 90-day cleanup.
 */
@Component
public class ConfirmAccountDeletionUsecase implements Usecase<ConfirmAccountDeletionUsecase.Input, Void> {

    public record Input(long userId, String code) {}

    private final AccountCodes codes;
    private final UserPort users;

    public ConfirmAccountDeletionUsecase(AccountCodes codes, UserPort users) {
        this.codes = codes;
        this.users = users;
    }

    @Override
    public Void execute(Input p) {
        codes.consume(p.userId(), VerificationPurpose.EXCLUSAO, p.code());
        users.remove(p.userId());
        return null;
    }
}
