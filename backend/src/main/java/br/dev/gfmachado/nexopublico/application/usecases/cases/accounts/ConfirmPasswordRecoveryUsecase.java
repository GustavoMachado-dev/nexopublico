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
 * Changes the password with the recovery code and ends all sessions; the person signs in again with the new password.
 * The new password is validated before the code, so that a password error does not use up a code attempt.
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
