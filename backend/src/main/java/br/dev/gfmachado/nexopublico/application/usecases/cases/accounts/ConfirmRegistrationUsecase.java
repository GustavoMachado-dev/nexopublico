package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.PendingRegistrationPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Segundo passo do cadastro: confere o código do cadastro pendente, cria a conta e abre a sessão. Código errado,
 * expirado ou com {@value AccountCodes#TENTATIVAS} tentativas: 400, sempre com a mesma mensagem.
 */
@Component
public class ConfirmRegistrationUsecase implements Usecase<ConfirmRegistrationUsecase.Input, AccountSessions.OpenSession> {

    public record Input(String email, String codigo, String userAgent) {}

    private final PendingRegistrationPort pendentes;
    private final UserPort users;
    private final AccountSessions sessoes;
    private final AccountParameters parameters;

    public ConfirmRegistrationUsecase(PendingRegistrationPort pendentes, UserPort users, AccountSessions sessoes,
                                    AccountParameters parameters) {
        this.pendentes = pendentes;
        this.users = users;
        this.sessoes = sessoes;
        this.parameters = parameters;
    }

    @Override
    public AccountSessions.OpenSession execute(Input p) {
        String chave = NormalizedEmail.from(p.email()).map(NormalizedEmail::chave).orElseThrow(InvalidCodeException::new);
        PendingRegistrationPort.Pending pending = pendentes.find(chave)
                .filter(x -> x.expiraEm().isAfter(OffsetDateTime.now(ZoneOffset.UTC)))
                .orElseThrow(InvalidCodeException::new);
        if (pending.tentativas() >= AccountCodes.ATTEMPTS) throw new InvalidCodeException();
        if (!VerificationCode.matches(pending.codeHash(), parameters.segredoCodigos(), VerificationPurpose.CADASTRO, chave, p.codigo())) {
            pendentes.countAttempt(chave);
            throw new InvalidCodeException();
        }
        pendentes.delete(chave);
        long id = users.create(pending.email(), pending.passwordHash(), pending.perfil(), pending.aceiteVersao(),
                pending.aceiteEm()).orElseThrow(InvalidCodeException::new);
        User usuario = users.byId(id).orElseThrow().usuario();
        return sessoes.open(usuario, p.userAgent());
    }
}
