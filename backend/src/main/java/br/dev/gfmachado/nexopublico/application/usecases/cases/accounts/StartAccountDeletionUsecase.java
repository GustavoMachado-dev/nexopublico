package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/** Input de exclusão da conta: senha atual; o código vai para o e-mail da conta. */
@Component
public class StartAccountDeletionUsecase implements Usecase<StartAccountDeletionUsecase.Input, Void> {

    public record Input(long usuarioId, String senha, String chaveIp) {}

    private final CurrentPasswordCheck senhaAtual;
    private final AccountCodes codigos;
    private final AccountLimits limites;
    private final AccountMail correio;

    public StartAccountDeletionUsecase(CurrentPasswordCheck senhaAtual, AccountCodes codigos, AccountLimits limites, AccountMail correio) {
        this.senhaAtual = senhaAtual;
        this.codigos = codigos;
        this.limites = limites;
        this.correio = correio;
    }

    @Override
    public Void executar(Input p) {
        User u = senhaAtual.conferir(p.usuarioId(), p.senha());
        limites.envioDeCodigo(NormalizedEmail.chave(u.email()), p.chaveIp());
        var m = AccountMessages.codigoExclusao(codigos.emitir(u.id(), VerificationPurpose.EXCLUSAO, null));
        correio.codigo("CODIGO_EXCLUSAO", u.id(), u.email(), m);
        return null;
    }
}
