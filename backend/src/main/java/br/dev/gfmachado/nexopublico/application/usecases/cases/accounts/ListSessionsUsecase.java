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
 * Lists the user's open sessions for the account page.
 * The displayed ID uses a token hash prefix. Identifying the current session
 * requires comparing the full hashes.
 */
@Component
public class ListSessionsUsecase implements Usecase<ListSessionsUsecase.Input, List<ListSessionsUsecase.Session>> {

    /** Identifies the user and carries the current token when available. */
    public record Input(
        long userId,
        String currentToken
    ) {}

    /** Contains the details shown on the account page for an open session. */
    public record Session(
        String id,
        String description,
        OffsetDateTime createdAt,
        OffsetDateTime expiresAt,
        boolean current
    ) {}

    /** Number of hexadecimal characters used in each displayed session ID. */
    static final int ID_LENGTH = 12;

    private final SessionPort sessions;

    /** Uses the supplied port to retrieve open sessions. */
    public ListSessionsUsecase(SessionPort sessions) {
        this.sessions = sessions;
    }

    /** Queries sessions using the current UTC time and maps them in the order returned by the port. */
    @Override
    public List<Session> execute(Input p) {
        byte[] current = (p.currentToken() == null
            ? new byte[0]
            : VerificationCode.hashToken(p.currentToken())
        );

        return sessions.ofUser(
            p.userId(),
            OffsetDateTime.now(ZoneOffset.UTC)
        ).stream()
            .map(s -> {
                byte[] tokenHash = s.tokenHash();
                String id = (HexFormat.of()
                    .formatHex(tokenHash)
                    .substring(0, ID_LENGTH)
                );

                return new Session(
                    id,
                    s.description(),
                    s.createdAt(),
                    s.expiresAt(),
                    Arrays.equals(tokenHash, current)
                );
            }).toList();
    }
}
