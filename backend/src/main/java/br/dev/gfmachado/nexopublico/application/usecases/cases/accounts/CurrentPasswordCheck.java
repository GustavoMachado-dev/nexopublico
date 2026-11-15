package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordHashPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

/** Confirmação da senha atual antes de operações sensíveis (troca de e-mail, exclusão); 401 se errada. */
@Component
public class CurrentPasswordCheck {

    private final UserPort usuarios;
    private final PasswordHashPort hash;

    public CurrentPasswordCheck(UserPort usuarios, PasswordHashPort hash) {
        this.usuarios = usuarios;
        this.hash = hash;
    }

    User conferir(long usuarioId, String senha) {
        UserPort.WithPassword c = usuarios.porId(usuarioId).orElseThrow(InvalidCredentialsException::new);
        if (senha == null || !hash.confere(senha, c.senhaHash())) throw new InvalidCredentialsException("Senha incorreta.");
        return c.usuario();
    }
}
