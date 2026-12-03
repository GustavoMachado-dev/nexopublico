package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import org.springframework.stereotype.Component;

import java.util.regex.Pattern;

/** Ends one of the user's own sessions by the id shown in the session list (ListSessionsUsecase). */
@Component
public class EndSessionUsecase implements Usecase<EndSessionUsecase.Input, Void> {

    /** Format of a displayed session id: {@link ListSessionsUsecase#ID_LENGTH} lowercase hex characters. */
    private static final Pattern ID_FORMAT = Pattern.compile("[0-9a-f]{" + ListSessionsUsecase.ID_LENGTH + "}");

    /** Identifies the signed-in user and carries the displayed id of the session to end. */
    public record Input(
        long userId,
        String id
    ) {}

    private final SessionPort sessions;

    /** Uses the session port to close the session. */
    public EndSessionUsecase(SessionPort sessions) {
        this.sessions = sessions;
    }

    /**
     * Checks the id format before closing the session among the user's own sessions.
     *
     * @throws ResourceNotFoundException (404) when the id is malformed or matches no open session of the user
     */
    @Override
    public Void execute(Input p) {
        if (!validId(p.id()) || !sessions.closeByPrefix(p.userId(), p.id())) {
            throw new ResourceNotFoundException("sessão", p.id());
        }

        return null;
    }

    /** Checks that the id is present and has the displayed format. */
    private static boolean validId(String id) {
        return id != null && ID_FORMAT.matcher(id).matches();
    }
}
