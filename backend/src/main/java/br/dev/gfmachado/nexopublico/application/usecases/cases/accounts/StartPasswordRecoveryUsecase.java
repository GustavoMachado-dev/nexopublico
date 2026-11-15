package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/** Envia o código de recuperação de senha se o e-mail tem conta; a resposta é a mesma se não tiver. */
@Component
public class StartPasswordRecoveryUsecase implements Usecase<StartPasswordRecoveryUsecase.Input, Void> {

    public record Input(String email, String chaveIp) {}

    private final UserPort usuarios;
    private final AccountCodes codigos;
    private final AccountLimits limites;
    private final AccountMail correio;

    public StartPasswordRecoveryUsecase(UserPort usuarios, AccountCodes codigos, AccountLimits limites, AccountMail correio) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.limites = limites;
        this.correio = correio;
    }

    @Override
    public Void executar(Input p) {
        String chave = NormalizedEmail.de(p.email()).map(NormalizedEmail::chave)
                .orElseThrow(() -> new InvalidDataException("email", "Informe um e-mail válido."));
        limites.envioDeCodigo(chave, p.chaveIp());
        usuarios.porEmail(chave).ifPresent(c -> {
            var m = AccountMessages.codigoRecuperacao(codigos.emitir(c.usuario().id(), VerificationPurpose.RECUPERACAO, null));
            correio.codigo("CODIGO_RECUPERACAO", c.usuario().id(), c.usuario().email(), m);
        });
        return null;
    }
}
