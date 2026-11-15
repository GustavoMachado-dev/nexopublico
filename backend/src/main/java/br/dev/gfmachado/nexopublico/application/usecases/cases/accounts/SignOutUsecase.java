package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

/** Encerra a sessão do token ou, com {@code todas}, todas as sessões do mesmo usuário. */
@Component
public class SignOutUsecase implements Usecase<SignOutUsecase.Input, Void> {

    public record Input(String token, boolean everyOne) {}

    private final SessionPort sessions;

    public SignOutUsecase(SessionPort sessions) {
        this.sessions = sessions;
    }

    @Override
    public Void execute(Input p) {
        if (p.token() == null) return null;
        byte[] hash = VerificationCode.hashToken(p.token());
        if (p.everyOne()) sessions.find(hash).ifPresent(s -> sessions.closeAll(s.userId()));
        else sessions.close(hash);
        return null;
    }
}
