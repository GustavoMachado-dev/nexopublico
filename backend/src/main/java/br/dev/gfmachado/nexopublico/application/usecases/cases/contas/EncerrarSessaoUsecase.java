package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.port.conta.SessaoPorta;
import org.springframework.stereotype.Component;

/** Encerra uma sessão do próprio usuário pelo id da lista de sessões (ListarSessoesUsecase). */
@Component
public class EncerrarSessaoUsecase implements Usecase<EncerrarSessaoUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String id) {}

    private final SessaoPorta sessoes;

    public EncerrarSessaoUsecase(SessaoPorta sessoes) {
        this.sessoes = sessoes;
    }

    @Override
    public Void executar(Pedido p) {
        if (p.id() == null || !p.id().matches("[0-9a-f]{" + ListarSessoesUsecase.TAMANHO_ID + "}")
                || !sessoes.encerrarPorPrefixo(p.usuarioId(), p.id())) {
            throw new RecursoNaoEncontradoException("sessão", p.id());
        }
        return null;
    }
}
