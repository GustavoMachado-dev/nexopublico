package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.LeakedPasswordPort;
import br.dev.gfmachado.nexopublico.core.rule.PasswordPolicy;
import org.springframework.stereotype.Component;

/** Validation and hashing of a chosen password (registration, recovery): length policy and known breaches. */
@Component
public class NewPassword {

    private final LeakedPasswordPort leakedItems;
    private final PasswordHashPort hash;

    public NewPassword(LeakedPasswordPort leakedItems, PasswordHashPort hash) {
        this.leakedItems = leakedItems;
        this.hash = hash;
    }

    /** Password hash; 400 if it does not meet the policy or appears in breaches. */
    String validateAndHash(String password) {
        PasswordPolicy.problem(password).ifPresent(p -> {
            throw new InvalidDataException("senha", p);
        });
        if (leakedItems.leaked(password)) {
            throw new InvalidDataException("senha",
                    "Senha muito comum. Escolha outra senha.");
        }
        return hash.generate(password);
    }
}
