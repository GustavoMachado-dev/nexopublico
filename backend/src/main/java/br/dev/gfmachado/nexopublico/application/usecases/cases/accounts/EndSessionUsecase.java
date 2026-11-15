package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import org.springframework.stereotype.Component;

/** Encerra uma sessão do próprio usuário pelo id da lista de sessões (ListSessionsUsecase). */
@Component
public class EndSessionUsecase implements Usecase<EndSessionUsecase.Input, Void> {

    public record Input(long userId, String id) {}

    private final SessionPort sessions;

    public EndSessionUsecase(SessionPort sessions) {
        this.sessions = sessions;
    }

    @Override
    public Void execute(Input p) {
        if (p.id() == null || !p.id().matches("[0-9a-f]{" + ListSessionsUsecase.ID_LENGTH + "}")
                || !sessions.closeByPrefix(p.userId(), p.id())) {
            throw new ResourceNotFoundException("sessão", p.id());
        }
        return null;
    }
}
