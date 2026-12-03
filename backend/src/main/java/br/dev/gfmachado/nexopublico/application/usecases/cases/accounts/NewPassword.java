package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.LeakedPasswordPort;
import br.dev.gfmachado.nexopublico.core.rule.PasswordPolicy;
import org.springframework.stereotype.Component;

/**
 * Validates and hashes a password chosen at registration or recovery, against the length
 * policy and the known breaches.
 */
@Component
public class NewPassword {

    private final LeakedPasswordPort leakedItems;
    private final PasswordHashPort hash;

    /** Receives the breached password lookup and the password hasher. */
    public NewPassword(LeakedPasswordPort leakedItems, PasswordHashPort hash) {
        this.leakedItems = leakedItems;
        this.hash = hash;
    }

    /**
     * Checks the policy before the breach lookup and hashes the accepted password.
     *
     * @return the password hash
     * @throws InvalidDataException (400) when the password breaks the policy or appears in breaches
     */
    String validateAndHash(String password) {
        PasswordPolicy.problem(password).ifPresent(p -> {
            throw new InvalidDataException("senha", p);
        });

        if (leakedItems.leaked(password)) {
            throw new InvalidDataException(
                "senha",
                "Senha muito comum. Escolha outra senha."
            );
        }

        return hash.generate(password);
    }
}
