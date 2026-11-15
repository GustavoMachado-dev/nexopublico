package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.SessionPort;
import br.dev.gfmachado.nexopublico.core.port.account.PasswordAttemptPort;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/**
 * Troca a senha com o código de recuperação e encerra todas as sessões; a pessoa entra de novo com a senha nova.
 * A senha nova é validada antes do código, para que um erro de senha não gaste uma tentativa do código.
 */
@Component
public class ConfirmPasswordRecoveryUsecase implements Usecase<ConfirmPasswordRecoveryUsecase.Input, Void> {

    public record Input(String email, String codigo, String novaSenha) {}

    private final UserPort usuarios;
    private final AccountCodes codigos;
    private final NewPassword senhaNova;
    private final SessionPort sessoes;
    private final PasswordAttemptPort tentativas;

    public ConfirmPasswordRecoveryUsecase(UserPort usuarios, AccountCodes codigos, NewPassword senhaNova, SessionPort sessoes,
                                       PasswordAttemptPort tentativas) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.senhaNova = senhaNova;
        this.sessoes = sessoes;
        this.tentativas = tentativas;
    }

    @Override
    public Void executar(Input p) {
        String senhaHash = senhaNova.validarEGerarHash(p.novaSenha());
        long id = NormalizedEmail.de(p.email()).map(NormalizedEmail::chave).flatMap(usuarios::porEmail)
                .map(c -> c.usuario().id()).orElseThrow(InvalidCodeException::new);
        codigos.consumir(id, VerificationPurpose.RECUPERACAO, p.codigo());
        usuarios.trocarSenha(id, senhaHash);
        sessoes.encerrarTodas(id);
        tentativas.limparDoUsuario(id);
        return null;
    }
}
