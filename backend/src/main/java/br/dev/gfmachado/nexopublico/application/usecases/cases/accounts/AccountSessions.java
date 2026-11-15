package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import br.dev.gfmachado.nexopublico.core.rule.BrowserDescription;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Abertura de sessão: token aleatório devolvido uma vez a quem entrou; no banco, só o SHA-256 dele. Validade de
 * {@link #VALIDITY}, renovada pelo uso (ValidateSessionUsecase).
 */
@Component
public class AccountSessions {

    public static final Duration VALIDITY = Duration.ofDays(30);

    /** @param token Só existe aqui e no cookie de quem entrou. */
    public record OpenSession(String token, OffsetDateTime expiraEm, User usuario) {}

    private final SessionPort sessoes;

    public AccountSessions(SessionPort sessoes) {
        this.sessoes = sessoes;
    }

    OpenSession open(User usuario, String userAgent) {
        String token = VerificationCode.token();
        OffsetDateTime expires = OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDITY);
        sessoes.create(VerificationCode.hashToken(token), usuario.id(), expires, BrowserDescription.from(userAgent));
        return new OpenSession(token, expires, usuario);
    }
}
