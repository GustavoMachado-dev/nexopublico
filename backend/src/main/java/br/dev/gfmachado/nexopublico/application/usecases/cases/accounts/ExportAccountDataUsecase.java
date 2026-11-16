package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCredentialsException;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** All the account's personal data (LGPD, portability): the registration and the open sessions. */
@Component
public class ExportAccountDataUsecase implements Usecase<Long, ExportAccountDataUsecase.Data> {

    public record Data(User user, List<ListSessionsUsecase.Session> sessions) {}

    private final UserPort users;
    private final ListSessionsUsecase sessions;

    public ExportAccountDataUsecase(UserPort users, ListSessionsUsecase sessions) {
        this.users = users;
        this.sessions = sessions;
    }

    @Override
    public Data execute(Long userId) {
        User u = users.byId(userId).orElseThrow(InvalidCredentialsException::new).user();
        return new Data(u, sessions.execute(new ListSessionsUsecase.Input(userId, null)));
    }
}
