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
    private final UserPort usuarios;
    private final AccountSessions sessoes;
    private final AccountParameters parametros;

    public ConfirmRegistrationUsecase(PendingRegistrationPort pendentes, UserPort usuarios, AccountSessions sessoes,
                                    AccountParameters parametros) {
        this.pendentes = pendentes;
        this.usuarios = usuarios;
        this.sessoes = sessoes;
        this.parametros = parametros;
    }

    @Override
    public AccountSessions.OpenSession executar(Input p) {
        String chave = NormalizedEmail.de(p.email()).map(NormalizedEmail::chave).orElseThrow(InvalidCodeException::new);
        PendingRegistrationPort.Pending pendente = pendentes.buscar(chave)
                .filter(x -> x.expiraEm().isAfter(OffsetDateTime.now(ZoneOffset.UTC)))
                .orElseThrow(InvalidCodeException::new);
        if (pendente.tentativas() >= AccountCodes.TENTATIVAS) throw new InvalidCodeException();
        if (!VerificationCode.confere(pendente.codigoHash(), parametros.segredoCodigos(), VerificationPurpose.CADASTRO, chave, p.codigo())) {
            pendentes.contarTentativa(chave);
            throw new InvalidCodeException();
        }
        pendentes.apagar(chave);
        long id = usuarios.criar(pendente.email(), pendente.senhaHash(), pendente.perfil(), pendente.aceiteVersao(),
                pendente.aceiteEm()).orElseThrow(InvalidCodeException::new);
        User usuario = usuarios.porId(id).orElseThrow().usuario();
        return sessoes.abrir(usuario, p.userAgent());
    }
}
