package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Gathers all of the account's personal data for LGPD portability: the registration and the open sessions. */
@Component
public class ExportAccountDataUsecase implements Usecase<Long, ExportAccountDataUsecase.Data> {

    /** Holds the account registration and its open sessions, none of them marked as current. */
    public record Data(
        User user,
        List<ListSessionsUsecase.Session> sessions
    ) {}

    private final UserPort users;
    private final ListSessionsUsecase sessions;

    /** Receives the account store and the session listing. */
    public ExportAccountDataUsecase(UserPort users, ListSessionsUsecase sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    /**
     * Loads the account before listing its open sessions without a current token.
     *
     * @throws InvalidCredentialsException (401) when the account no longer exists
     */
    @Override
    public Data execute(Long userId) {
        User u = (users.byId(userId)
            .orElseThrow(InvalidCredentialsException::new)
            .user()
        );

        return new Data(
            u,
            sessions.execute(new ListSessionsUsecase.Input(userId, null))
        );
    }
}
