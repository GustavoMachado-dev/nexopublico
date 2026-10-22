package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.EmailNormalizado;
import org.springframework.stereotype.Component;

/**
 * Pedido de troca de e-mail: senha atual + novo e-mail; o código vai para o novo endereço (prova que é de quem
 * pediu). Se o novo e-mail já tem conta, ele recebe um aviso em vez do código, e a resposta é a mesma.
 */
@Component
public class IniciarTrocaEmailUsecase implements Usecase<IniciarTrocaEmailUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String senha, String novoEmail, String chaveIp) {}

    private final ConfereSenhaAtual senhaAtual;
    private final UsuarioPorta usuarios;
    private final CodigosConta codigos;
    private final LimitesConta limites;
    private final CorreioConta correio;

    public IniciarTrocaEmailUsecase(ConfereSenhaAtual senhaAtual, UsuarioPorta usuarios, CodigosConta codigos,
                                    LimitesConta limites, CorreioConta correio) {
        this.senhaAtual = senhaAtual;
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.limites = limites;
        this.correio = correio;
    }

    @Override
    public Void executar(Pedido p) {
        String novo = EmailNormalizado.de(p.novoEmail())
                .orElseThrow(() -> new DadoInvalidoException("novoEmail", "Informe um e-mail válido."));
        Usuario u = senhaAtual.conferir(p.usuarioId(), p.senha());
        String chave = EmailNormalizado.chave(novo);
        if (chave.equals(EmailNormalizado.chave(u.email()))) {
            throw new DadoInvalidoException("novoEmail", "Este já é o e-mail da conta.");
        }
        limites.envioDeCodigo(chave, p.chaveIp());
        if (usuarios.porEmail(chave).isPresent()) {
            var m = MensagensConta.emailEmUso();
            correio.aviso("AVISO_EMAIL_EM_USO", null, novo, m.assunto(), m.texto());
            return null;
        }
        var m = MensagensConta.codigoTrocaEmail(codigos.emitir(u.id(), FinalidadeCodigo.TROCA_EMAIL, novo));
        correio.codigo("CODIGO_TROCA_EMAIL", u.id(), novo, m.assunto(), m.texto());
        return null;
    }
}
