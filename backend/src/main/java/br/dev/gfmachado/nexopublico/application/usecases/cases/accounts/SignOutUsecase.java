package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

/** Ends the token's session or, with {@code everyOne}, all sessions of the same user. */
@Component
public class SignOutUsecase implements Usecase<SignOutUsecase.Input, Void> {

    /** Carries the session token, null when the request has none, and whether to end every session of its user. */
    public record Input(
        String token,
        boolean everyOne
    ) {}

    private final SessionPort sessions;

    /** Uses the session port to close sessions. */
    public SignOutUsecase(SessionPort sessions) {
        this.sessions = sessions;
    }

    /** Ignores a request without a token; otherwise finds the session by the token's hash. */
    @Override
    public Void execute(Input p) {
        if (p.token() == null) {
            return null;
        }

        byte[] hash = VerificationCode.hashToken(p.token());

        if (p.everyOne()) {
            sessions.find(hash).ifPresent(s -> sessions.closeAll(s.userId()));
        } else {
            sessions.close(hash);
        }

        return null;
    }
}
