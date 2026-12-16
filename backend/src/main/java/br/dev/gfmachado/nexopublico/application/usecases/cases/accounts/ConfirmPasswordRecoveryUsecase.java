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
 * Resets the password using a recovery code, closes all sessions and clears
 * password attempts. The user then signs in with the new password.
 */
@Component
public class ConfirmPasswordRecoveryUsecase implements Usecase<ConfirmPasswordRecoveryUsecase.Input, Void> {

    /** Carries the account email, recovery code and new password to validate. */
    public record Input(
        String email,
        String code,
        String newPasswordValue
    ) {}

    private final UserPort users;
    private final AccountCodes codes;
    private final NewPassword newPassword;
    private final SessionPort sessions;
    private final PasswordAttemptPort attempts;

    /** Receives account storage, code verification, password validation and session services. */
    public ConfirmPasswordRecoveryUsecase(
        UserPort users,
        AccountCodes codes,
        NewPassword newPassword,
        SessionPort sessions,
        PasswordAttemptPort attempts
    ) {
        this.users = users;
        this.codes = codes;
        this.newPassword = newPassword;
        this.sessions = sessions;
        this.attempts = attempts;
    }

    /**
     * Checks the recovery code before validating the new password, so the breach
     * lookup and the hash run only for whoever holds the code. The code is used
     * only after the password is accepted: a rejected password does not spend it.
     */
    @Override
    public Void execute(Input p) {
        long id = requireUserId(p.email());

        var code = codes.check(
            id,
            VerificationPurpose.RECUPERACAO,
            p.code()
        );

        String passwordHash = newPassword.validateAndHash(p.newPasswordValue());
        codes.use(code);

        users.changePassword(id, passwordHash);
        sessions.closeAll(id);
        attempts.clearForUser(id);

        return null;
    }

    /** Resolves the account through its normalized email and raises an invalid code error if absent. */
    private long requireUserId(String email) {
        return (NormalizedEmail.from(email)
            .map(NormalizedEmail::key)
            .flatMap(users::byEmail)
            .map(c -> c.user().id())
            .orElseThrow(InvalidCodeException::new)
        );
    }
}
