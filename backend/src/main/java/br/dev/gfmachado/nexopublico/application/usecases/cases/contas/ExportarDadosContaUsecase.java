package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CredenciaisInvalidasException;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import org.springframework.stereotype.Component;

import java.util.List;

/** Todos os dados pessoais da conta (LGPD, portabilidade): o cadastro e as sessões abertas. */
@Component
public class ExportarDadosContaUsecase implements Usecase<Long, ExportarDadosContaUsecase.Dados> {

    public record Dados(Usuario usuario, List<ListarSessoesUsecase.Sessao> sessoes) {}

    private final UsuarioPorta usuarios;
    private final ListarSessoesUsecase sessoes;

    public ExportarDadosContaUsecase(UsuarioPorta usuarios, ListarSessoesUsecase sessoes) {
        this.usuarios = usuarios;
        this.sessoes = sessoes;
    }

    @Override
    public Dados executar(Long usuarioId) {
        Usuario u = usuarios.porId(usuarioId).orElseThrow(CredenciaisInvalidasException::new).usuario();
        return new Dados(u, sessoes.executar(new ListarSessoesUsecase.Pedido(usuarioId, null)));
    }
}
