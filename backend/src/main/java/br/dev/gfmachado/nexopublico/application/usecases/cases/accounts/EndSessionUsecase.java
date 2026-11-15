package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import org.springframework.stereotype.Component;

/** Encerra uma sessão do próprio usuário pelo id da lista de sessões (ListSessionsUsecase). */
@Component
public class EndSessionUsecase implements Usecase<EndSessionUsecase.Input, Void> {

    public record Input(long usuarioId, String id) {}

    private final SessionPort sessoes;

    public EndSessionUsecase(SessionPort sessoes) {
        this.sessoes = sessoes;
    }

    @Override
    public Void executar(Input p) {
        if (p.id() == null || !p.id().matches("[0-9a-f]{" + ListSessionsUsecase.TAMANHO_ID + "}")
                || !sessoes.encerrarPorPrefixo(p.usuarioId(), p.id())) {
            throw new ResourceNotFoundException("sessão", p.id());
        }
        return null;
    }
}
