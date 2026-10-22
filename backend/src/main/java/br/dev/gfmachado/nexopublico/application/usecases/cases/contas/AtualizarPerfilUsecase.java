package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CredenciaisInvalidasException;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.PerfilUsuario;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.PoliticaPerfil;
import br.dev.gfmachado.nexopublico.core.rule.PoliticaPrivacidade;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Troca o perfil da conta (nome, nascimento, UF, perfil de uso), com as mesmas regras do cadastro. Uma conta sem o
 * aceite da versão vigente dos termos só salva o perfil junto com o aceite.
 */
@Component
public class AtualizarPerfilUsecase implements Usecase<AtualizarPerfilUsecase.Pedido, Void> {

    /** @param hoje Data de hoje em Brasília, para a idade. */
    public record Pedido(long usuarioId, String nome, LocalDate nascimento, String uf, String perfil, boolean aceite, LocalDate hoje) {}

    private final UsuarioPorta usuarios;

    public AtualizarPerfilUsecase(UsuarioPorta usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Void executar(Pedido p) {
        Usuario u = usuarios.porId(p.usuarioId()).orElseThrow(CredenciaisInvalidasException::new).usuario();
        PerfilUsuario perfil = PoliticaPerfil.validar(p.nome(), p.nascimento(), p.uf(), p.perfil(), p.hoje());
        boolean vigente = PoliticaPrivacidade.aceiteVigente(u.aceiteVersao());
        if (!vigente && !p.aceite()) throw new DadoInvalidoException("aceite", "Aceite os Termos de uso e a Política de privacidade para continuar.");
        usuarios.atualizarPerfil(p.usuarioId(), perfil);
        if (!vigente) usuarios.registrarAceite(p.usuarioId(), PoliticaPrivacidade.VERSAO);
        return null;
    }
}
