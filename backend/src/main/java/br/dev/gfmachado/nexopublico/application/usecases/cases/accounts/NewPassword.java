package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.LeakedPasswordPort;
import br.dev.gfmachado.nexopublico.core.rule.PasswordPolicy;
import org.springframework.stereotype.Component;

/** Validação e hash de uma senha escolhida (cadastro, recuperação): política de tamanho e vazamentos conhecidos. */
@Component
public class NewPassword {

    private final LeakedPasswordPort leakedItems;
    private final PasswordHashPort hash;

    public NewPassword(LeakedPasswordPort leakedItems, PasswordHashPort hash) {
        this.leakedItems = leakedItems;
        this.hash = hash;
    }

    /** Hash da senha; 400 se não atende à política ou aparece em vazamentos. */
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
