package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/** Confirms the current password before sensitive operations, such as an email change or a deletion. */
@Component
public class CurrentPasswordCheck {

    private final UserPort users;
    private final PasswordHashPort hash;

    /** Receives the account store and the password hasher. */
    public CurrentPasswordCheck(UserPort users, PasswordHashPort hash) {
        this.users = users;
        this.hash = hash;
    }

    /**
     * Checks the typed password against the user's stored hash.
     *
     * @param password password typed by the user; null is rejected
     * @return the user whose password matched
     * @throws InvalidCredentialsException (401) when the user does not exist or the password
     *     is missing or wrong
     */
    User check(long userId, String password) {
        UserPort.WithPassword c = users.byId(userId).orElseThrow(InvalidCredentialsException::new);

        if (password == null || !hash.matches(password, c.passwordHash())) {
            throw new InvalidCredentialsException("Senha incorreta.");
        }

        return c.user();
    }
}
