package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.LeakedPasswordPort;
import br.dev.gfmachado.nexopublico.core.rule.PasswordPolicy;
import org.springframework.stereotype.Component;

/** Validação e hash de uma senha escolhida (cadastro, recuperação): política de tamanho e vazamentos conhecidos. */
@Component
public class NewPassword {

    private final LeakedPasswordPort vazadas;
    private final PasswordHashPort hash;

    public NewPassword(LeakedPasswordPort vazadas, PasswordHashPort hash) {
        this.vazadas = vazadas;
        this.hash = hash;
    }

    /** Hash da senha; 400 se não atende à política ou aparece em vazamentos. */
    String validarEGerarHash(String senha) {
        PasswordPolicy.problema(senha).ifPresent(p -> {
            throw new InvalidDataException("senha", p);
        });
        if (vazadas.vazada(senha)) {
            throw new InvalidDataException("senha",
                    "Senha muito comum. Escolha outra senha.");
        }
        return hash.gerar(senha);
    }
}
