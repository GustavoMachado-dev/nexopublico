package br.dev.gfmachado.nexopublico.application.usecases.cases.chaves;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.port.conta.ChaveApiPorta;
import org.springframework.stereotype.Component;

/** Revoga uma chave da própria conta; 404 se não existe, já foi revogada ou é de outra conta. */
@Component
public class RevogarChaveApiUsecase implements Usecase<RevogarChaveApiUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, long id) {}

    private final ChaveApiPorta chaves;

    public RevogarChaveApiUsecase(ChaveApiPorta chaves) {
        this.chaves = chaves;
    }

    @Override
    public Void executar(Pedido p) {
        if (!chaves.revogar(p.usuarioId(), p.id())) throw new RecursoNaoEncontradoException("chave", p.id());
        return null;
    }
}
