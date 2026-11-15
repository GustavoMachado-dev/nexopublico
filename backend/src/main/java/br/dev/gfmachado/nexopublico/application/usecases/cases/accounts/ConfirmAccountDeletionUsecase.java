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

    public record Input(long usuarioId, String codigo) {}

    private final AccountCodes codigos;
    private final UserPort usuarios;

    public ConfirmAccountDeletionUsecase(AccountCodes codigos, UserPort usuarios) {
        this.codigos = codigos;
        this.usuarios = usuarios;
    }

    @Override
    public Void executar(Input p) {
        codigos.consumir(p.usuarioId(), VerificationPurpose.EXCLUSAO, p.codigo());
        usuarios.excluir(p.usuarioId());
        return null;
    }
}
