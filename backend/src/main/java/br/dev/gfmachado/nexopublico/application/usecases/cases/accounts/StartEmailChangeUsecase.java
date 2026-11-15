package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.User;
import br.dev.gfmachado.nexopublico.core.port.account.UserPort;
import br.dev.gfmachado.nexopublico.core.rule.NormalizedEmail;
import org.springframework.stereotype.Component;

/**
 * Input de troca de e-mail: senha atual + novo e-mail; o código vai para o novo endereço (prova que é de quem
 * pediu). Se o novo e-mail já tem conta, ele recebe um aviso em vez do código, e a resposta é a mesma.
 */
@Component
public class StartEmailChangeUsecase implements Usecase<StartEmailChangeUsecase.Input, Void> {

    public record Input(long usuarioId, String senha, String novoEmail, String chaveIp) {}

    private final CurrentPasswordCheck senhaAtual;
    private final UserPort usuarios;
    private final AccountCodes codigos;
    private final AccountLimits limites;
    private final AccountMail correio;

    public StartEmailChangeUsecase(CurrentPasswordCheck senhaAtual, UserPort usuarios, AccountCodes codigos,
                                    AccountLimits limites, AccountMail correio) {
        this.senhaAtual = senhaAtual;
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.limites = limites;
        this.correio = correio;
    }

    @Override
    public Void executar(Input p) {
        String novo = NormalizedEmail.de(p.novoEmail())
                .orElseThrow(() -> new InvalidDataException("novoEmail", "Informe um e-mail válido."));
        User u = senhaAtual.conferir(p.usuarioId(), p.senha());
        String chave = NormalizedEmail.chave(novo);
        if (chave.equals(NormalizedEmail.chave(u.email()))) {
            throw new InvalidDataException("novoEmail", "Este já é o e-mail da conta.");
        }
        limites.envioDeCodigo(chave, p.chaveIp());
        if (usuarios.porEmail(chave).isPresent()) {
            var m = AccountMessages.emailEmUso();
            correio.aviso("AVISO_EMAIL_EM_USO", null, novo, m);
            return null;
        }
        var m = AccountMessages.codigoTrocaEmail(codigos.emitir(u.id(), VerificationPurpose.TROCA_EMAIL, novo));
        correio.codigo("CODIGO_TROCA_EMAIL", u.id(), novo, m);
        return null;
    }
}
