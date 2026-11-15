package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/**
 * Exclui a conta com o código: apaga o usuário e, em cascata, sessões, códigos e tentativas. Os registros de envio
 * de e-mail ficam sem o vínculo com o usuário (ON DELETE SET NULL) e saem na limpeza de 90 dias.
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
