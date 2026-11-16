package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;

/**
 * The user's open sessions, for the account page. Each one is identified by the first 12 characters of the
 * token hash (not by the token), which is enough to end it and does not allow using it.
 */
@Component
public class ListSessionsUsecase implements Usecase<ListSessionsUsecase.Input, List<ListSessionsUsecase.Session>> {

    public record Input(long userId, String currentToken) {}

    public record Session(String id, String description, OffsetDateTime createdAt, OffsetDateTime expiresAt, boolean current) {}

    static final int ID_LENGTH = 12;

    private final SessionPort sessions;

    public ListSessionsUsecase(SessionPort sessions) {
        this.sessions = sessions;
    }

    @Override
    public List<Session> execute(Input p) {
        byte[] current = p.currentToken() == null ? new byte[0] : VerificationCode.hashToken(p.currentToken());
        return sessions.ofUser(p.userId(), OffsetDateTime.now(ZoneOffset.UTC)).stream()
                .map(s -> new Session(HexFormat.of().formatHex(s.tokenHash()).substring(0, ID_LENGTH), s.description(),
                        s.createdAt(), s.expiresAt(), Arrays.equals(s.tokenHash(), current)))
                .toList();
    }
}
