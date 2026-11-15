package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/** Confirmação da senha atual antes de operações sensíveis (troca de e-mail, exclusão); 401 se errada. */
@Component
public class CurrentPasswordCheck {

    private final UserPort users;
    private final PasswordHashPort hash;

    public CurrentPasswordCheck(UserPort users, PasswordHashPort hash) {
        this.users = users;
        this.hash = hash;
    }

    User check(long userId, String password) {
        UserPort.WithPassword c = users.byId(userId).orElseThrow(InvalidCredentialsException::new);
        if (password == null || !hash.matches(password, c.passwordHash())) throw new InvalidCredentialsException("Senha incorreta.");
        return c.user();
    }
}
