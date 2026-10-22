package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.EmailNormalizado;
import org.springframework.stereotype.Component;

/** Envia o código de recuperação de senha se o e-mail tem conta; a resposta é a mesma se não tiver. */
@Component
public class IniciarRecuperacaoUsecase implements Usecase<IniciarRecuperacaoUsecase.Pedido, Void> {

    public record Pedido(String email, String chaveIp) {}

    private final UsuarioPorta usuarios;
    private final CodigosConta codigos;
    private final LimitesConta limites;
    private final CorreioConta correio;

    public IniciarRecuperacaoUsecase(UsuarioPorta usuarios, CodigosConta codigos, LimitesConta limites, CorreioConta correio) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.limites = limites;
        this.correio = correio;
    }

    @Override
    public Void executar(Pedido p) {
        String chave = EmailNormalizado.de(p.email()).map(EmailNormalizado::chave)
                .orElseThrow(() -> new DadoInvalidoException("email", "Informe um e-mail válido."));
        limites.envioDeCodigo(chave, p.chaveIp());
        usuarios.porEmail(chave).ifPresent(c -> {
            var m = MensagensConta.codigoRecuperacao(codigos.emitir(c.usuario().id(), FinalidadeCodigo.RECUPERACAO, null));
            correio.codigo("CODIGO_RECUPERACAO", c.usuario().id(), c.usuario().email(), m.assunto(), m.texto());
        });
        return null;
    }
}
