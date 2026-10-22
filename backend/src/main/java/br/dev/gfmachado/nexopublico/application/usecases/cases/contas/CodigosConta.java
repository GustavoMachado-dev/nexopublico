package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.core.exception.CodigoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.port.conta.CodigoPorta;
import br.dev.gfmachado.nexopublico.core.rule.CodigoVerificacao;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Códigos de contas existentes (recuperação, troca de e-mail, exclusão): {@value CodigoVerificacao#DIGITOS} dígitos,
 * validade de {@link #VALIDADE}, até {@value #TENTATIVAS} tentativas, uso único. O alvo do HMAC é o id do usuário.
 */
@Component
public class CodigosConta {

    public static final Duration VALIDADE = Duration.ofMinutes(10);
    public static final int TENTATIVAS = 5;

    private final CodigoPorta codigos;
    private final ParametrosConta parametros;

    public CodigosConta(CodigoPorta codigos, ParametrosConta parametros) {
        this.codigos = codigos;
        this.parametros = parametros;
    }

    /** Gera e grava um código; devolve o código para o e-mail (não é gravado em claro). */
    String emitir(long usuarioId, FinalidadeCodigo finalidade, String dado) {
        String codigo = CodigoVerificacao.gerar();
        codigos.criar(usuarioId, finalidade, CodigoVerificacao.hash(parametros.segredoCodigos(), finalidade,
                String.valueOf(usuarioId), codigo), dado, OffsetDateTime.now(ZoneOffset.UTC).plus(VALIDADE));
        return codigo;
    }

    /** Confere e consome o código; 400 (sempre a mesma mensagem) se errado, expirado, usado ou esgotado. */
    CodigoPorta.Codigo consumir(long usuarioId, FinalidadeCodigo finalidade, String digitado) {
        CodigoPorta.Codigo c = codigos.vigente(usuarioId, finalidade, OffsetDateTime.now(ZoneOffset.UTC))
                .orElseThrow(CodigoInvalidoException::new);
        if (c.tentativas() >= TENTATIVAS) throw new CodigoInvalidoException();
        if (!CodigoVerificacao.confere(c.codigoHash(), parametros.segredoCodigos(), finalidade, String.valueOf(usuarioId), digitado)) {
            codigos.contarTentativa(c.id());
            throw new CodigoInvalidoException();
        }
        codigos.usar(c.id());
        return c;
    }
}
