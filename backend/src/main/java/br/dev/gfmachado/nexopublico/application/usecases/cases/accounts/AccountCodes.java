package br.dev.gfmachado.nexopublico.application.usecases.cases.accounts;

import br.dev.gfmachado.nexopublico.core.exception.InvalidCodeException;
import br.dev.gfmachado.nexopublico.core.model.VerificationPurpose;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.port.account.CodePort;
import br.dev.gfmachado.nexopublico.core.rule.VerificationCode;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Códigos de contas existentes (recuperação, troca de e-mail, exclusão): {@value VerificationCode#DIGITOS} dígitos,
 * validade de {@link #VALIDADE}, até {@value #TENTATIVAS} tentativas, uso único. O alvo do HMAC é o id do usuário.
 */
@Component
public class AccountCodes {

    public static final Duration VALIDADE = Duration.ofMinutes(10);
    public static final int TENTATIVAS = 5;

    private final CodePort codigos;
    private final AccountParameters parametros;

    public AccountCodes(CodePort codigos, AccountParameters parametros) {
        this.codigos = codigos;
        this.parametros = parametros;
    }

    /** Gera e grava um código; devolve o código para o e-mail (não é gravado em claro). */
    String emitir(long usuarioId, VerificationPurpose finalidade, String dado) {
        String codigo = VerificationCode.gerar();
        codigos.criar(usuarioId, finalidade, VerificationCode.hash(parametros.segredoCodigos(), finalidade,
                String.valueOf(usuarioId), codigo), dado, OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDADE));
        return codigo;
    }

    /** Confere e consome o código; 400 (sempre a mesma mensagem) se errado, expirado, usado ou esgotado. */
    CodePort.Code consumir(long usuarioId, VerificationPurpose finalidade, String digitado) {
        CodePort.Code c = codigos.vigente(usuarioId, finalidade, OffsetDateTime.now(ZoneOffset.UTC))
                .orElseThrow(InvalidCodeException::new);
        if (c.tentativas() >= TENTATIVAS) throw new InvalidCodeException();
        if (!VerificationCode.confere(c.codigoHash(), parametros.segredoCodigos(), finalidade, String.valueOf(usuarioId), digitado)) {
            codigos.contarTentativa(c.id());
            throw new InvalidCodeException();
        }
        codigos.usar(c.id());
        return c;
    }
}
