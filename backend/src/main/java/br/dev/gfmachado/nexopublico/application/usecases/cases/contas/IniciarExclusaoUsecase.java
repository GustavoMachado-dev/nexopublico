package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.rule.EmailNormalizado;
import org.springframework.stereotype.Component;

/** Pedido de exclusão da conta: senha atual; o código vai para o e-mail da conta. */
@Component
public class IniciarExclusaoUsecase implements Usecase<IniciarExclusaoUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String senha, String chaveIp) {}

    private final ConfereSenhaAtual senhaAtual;
    private final CodigosConta codigos;
    private final LimitesConta limites;
    private final CorreioConta correio;

    public IniciarExclusaoUsecase(ConfereSenhaAtual senhaAtual, CodigosConta codigos, LimitesConta limites, CorreioConta correio) {
        this.senhaAtual = senhaAtual;
        this.codigos = codigos;
        this.limites = limites;
        this.correio = correio;
    }

    @Override
    public Void executar(Pedido p) {
        Usuario u = senhaAtual.conferir(p.usuarioId(), p.senha());
        limites.envioDeCodigo(EmailNormalizado.chave(u.email()), p.chaveIp());
        var m = MensagensConta.codigoExclusao(codigos.emitir(u.id(), FinalidadeCodigo.EXCLUSAO, null));
        correio.codigo("CODIGO_EXCLUSAO", u.id(), u.email(), m.assunto(), m.texto());
        return null;
    }
}
