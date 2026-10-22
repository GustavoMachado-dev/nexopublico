package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CodigoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.port.conta.SessaoPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.TentativaSenhaPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import br.dev.gfmachado.nexopublico.core.rule.EmailNormalizado;
import org.springframework.stereotype.Component;

/**
 * Troca a senha com o código de recuperação e encerra todas as sessões; a pessoa entra de novo com a senha nova.
 * A senha nova é validada antes do código, para que um erro de senha não gaste uma tentativa do código.
 */
@Component
public class ConfirmarRecuperacaoUsecase implements Usecase<ConfirmarRecuperacaoUsecase.Pedido, Void> {

    public record Pedido(String email, String codigo, String novaSenha) {}

    private final UsuarioPorta usuarios;
    private final CodigosConta codigos;
    private final SenhaNova senhaNova;
    private final SessaoPorta sessoes;
    private final TentativaSenhaPorta tentativas;

    public ConfirmarRecuperacaoUsecase(UsuarioPorta usuarios, CodigosConta codigos, SenhaNova senhaNova, SessaoPorta sessoes,
                                       TentativaSenhaPorta tentativas) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.senhaNova = senhaNova;
        this.sessoes = sessoes;
        this.tentativas = tentativas;
    }

    @Override
    public Void executar(Pedido p) {
        String senhaHash = senhaNova.validarEGerarHash(p.novaSenha());
        long id = EmailNormalizado.de(p.email()).map(EmailNormalizado::chave).flatMap(usuarios::porEmail)
                .map(c -> c.usuario().id()).orElseThrow(CodigoInvalidoException::new);
        codigos.consumir(id, FinalidadeCodigo.RECUPERACAO, p.codigo());
        usuarios.trocarSenha(id, senhaHash);
        sessoes.encerrarTodas(id);
        tentativas.limparDoUsuario(id);
        return null;
    }
}
