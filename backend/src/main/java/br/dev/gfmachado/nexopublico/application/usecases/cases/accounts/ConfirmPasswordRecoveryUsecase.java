package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordAttemptPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/**
 * Troca a senha com o código de recuperação e encerra todas as sessões; a pessoa entra de novo com a senha nova.
 * A senha nova é validada antes do código, para que um erro de senha não gaste uma tentativa do código.
 */
@Component
public class ConfirmPasswordRecoveryUsecase implements Usecase<ConfirmPasswordRecoveryUsecase.Input, Void> {

    public record Input(String email, String codigo, String novaSenha) {}

    private final UserPort users;
    private final AccountCodes codigos;
    private final NewPassword newPassword;
    private final SessionPort sessoes;
    private final PasswordAttemptPort tentativas;

    public ConfirmPasswordRecoveryUsecase(UserPort users, AccountCodes codigos, NewPassword newPassword, SessionPort sessoes,
                                       PasswordAttemptPort tentativas) {
        this.users = users;
        this.codigos = codigos;
        this.newPassword = newPassword;
        this.sessoes = sessoes;
        this.tentativas = tentativas;
    }

    @Override
    public Void execute(Input p) {
        String passwordHash = newPassword.validateAndHash(p.novaSenha());
        long id = NormalizedEmail.from(p.email()).map(NormalizedEmail::chave).flatMap(users::byEmail)
                .map(c -> c.usuario().id()).orElseThrow(InvalidCodeException::new);
        codigos.consume(id, VerificationPurpose.RECUPERACAO, p.codigo());
        users.changePassword(id, passwordHash);
        sessoes.closeAll(id);
        tentativas.clearForUser(id);
        return null;
    }
}
