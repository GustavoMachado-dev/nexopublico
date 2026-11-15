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

    public record Input(long usuarioId, String codigo) {}

    private final UserPort usuarios;
    private final AccountCodes codigos;
    private final AccountMail correio;
    private final AccountParameters parametros;

    public ConfirmEmailChangeUsecase(UserPort usuarios, AccountCodes codigos, AccountMail correio, AccountParameters parametros) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Void executar(Input p) {
        User antes = usuarios.porId(p.usuarioId()).orElseThrow(InvalidCodeException::new).usuario();
        CodePort.Code c = codigos.consumir(p.usuarioId(), VerificationPurpose.TROCA_EMAIL, p.codigo());
        if (!usuarios.trocarEmail(p.usuarioId(), c.dado())) throw new InvalidCodeException();
        var m = AccountMessages.emailTrocado(c.dado(), parametros.emailPrivacidade());
        correio.aviso("AVISO_EMAIL_TROCADO", p.usuarioId(), antes.email(), m);
        return null;
    }
}
