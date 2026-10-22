package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.PoliticaPerfil;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Troca o perfil da conta (nome, nascimento, UF, perfil de uso), com as mesmas regras do cadastro. */
@Component
public class AtualizarPerfilUsecase implements Usecase<AtualizarPerfilUsecase.Pedido, Void> {

    /** @param hoje Data de hoje em Brasília, para a idade. */
    public record Pedido(long usuarioId, String nome, LocalDate nascimento, String uf, String perfil, LocalDate hoje) {}

    private final UsuarioPorta usuarios;

    public AtualizarPerfilUsecase(UsuarioPorta usuarios) {
        this.usuarios = usuarios;
    }

    @Override
    public Void executar(Pedido p) {
        usuarios.atualizarPerfil(p.usuarioId(), PoliticaPerfil.validar(p.nome(), p.nascimento(), p.uf(), p.perfil(), p.hoje()));
        return null;
    }
}
