package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.core.exception.CredenciaisInvalidasException;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.HashSenhaPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import org.springframework.stereotype.Component;

/** Confirmação da senha atual antes de operações sensíveis (troca de e-mail, exclusão); 401 se errada. */
@Component
public class ConfereSenhaAtual {

    private final UsuarioPorta usuarios;
    private final HashSenhaPorta hash;

    public ConfereSenhaAtual(UsuarioPorta usuarios, HashSenhaPorta hash) {
        this.usuarios = usuarios;
        this.hash = hash;
    }

    Usuario conferir(long usuarioId, String senha) {
        UsuarioPorta.ComSenha c = usuarios.porId(usuarioId).orElseThrow(CredenciaisInvalidasException::new);
        if (senha == null || !hash.confere(senha, c.senhaHash())) throw new CredenciaisInvalidasException("Senha incorreta.");
        return c.usuario();
    }
}
