package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.UserSession;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Usuário de uma sessão, se ela existe e não expirou. A validade é renovada pelo uso, no máximo uma vez por dia
 * (para não gravar a cada página).
 */
@Component
public class ValidateSessionUsecase implements Usecase<String, Optional<User>> {

    private final SessionPort sessoes;
    private final UserPort usuarios;

    public ValidateSessionUsecase(SessionPort sessoes, UserPort usuarios) {
        this.sessoes = sessoes;
        this.usuarios = usuarios;
    }

    @Override
    public Optional<User> executar(String token) {
        if (token == null || token.isBlank() || token.length() > 100) return Optional.empty();
        byte[] hash = VerificationCode.hashToken(token);
        OffsetDateTime agora = OffsetDateTime.now(ZoneOffset.UTC);
        Optional<UserSession> sessao = sessoes.buscar(hash).filter(s -> s.expiraEm().isAfter(agora));
        if (sessao.isEmpty()) return Optional.empty();
        OffsetDateTime novaValidade = agora.plus(AccountSessions.VALIDADE);
        if (Duration.between(sessao.get().expiraEm(), novaValidade).compareTo(Duration.ofDays(1)) > 0) {
            sessoes.renovar(hash, novaValidade);
        }
        return usuarios.porId(sessao.get().usuarioId()).map(UserPort.WithPassword::usuario);
    }
}
