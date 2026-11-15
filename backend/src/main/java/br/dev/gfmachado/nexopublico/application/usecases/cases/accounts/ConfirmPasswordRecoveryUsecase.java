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

    public record Input(String email, String code, String newPasswordValue) {}

    private final UserPort users;
    private final AccountCodes codes;
    private final NewPassword newPassword;
    private final SessionPort sessions;
    private final PasswordAttemptPort attempts;

    public ConfirmPasswordRecoveryUsecase(UserPort users, AccountCodes codes, NewPassword newPassword, SessionPort sessions,
                                       PasswordAttemptPort attempts) {
        this.users = users;
        this.codes = codes;
        this.newPassword = newPassword;
        this.sessions = sessions;
        this.attempts = attempts;
    }

    @Override
    public Void execute(Input p) {
        String passwordHash = newPassword.validateAndHash(p.newPasswordValue());
        long id = NormalizedEmail.from(p.email()).map(NormalizedEmail::key).flatMap(users::byEmail)
                .map(c -> c.user().id()).orElseThrow(InvalidCodeException::new);
        codes.consume(id, VerificationPurpose.RECUPERACAO, p.code());
        users.changePassword(id, passwordHash);
        sessions.closeAll(id);
        attempts.clearForUser(id);
        return null;
    }
}
