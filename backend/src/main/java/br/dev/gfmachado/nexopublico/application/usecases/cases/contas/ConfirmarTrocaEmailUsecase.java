package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.CodigoInvalidoException;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.model.ParametrosConta;
import br.dev.gfmachado.nexopublico.core.model.Usuario;
import br.dev.gfmachado.nexopublico.core.port.conta.CodigoPorta;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import org.springframework.stereotype.Component;

/** Confirma a troca com o código enviado ao novo e-mail e avisa o endereço antigo. */
@Component
public class ConfirmarTrocaEmailUsecase implements Usecase<ConfirmarTrocaEmailUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String codigo) {}

    private final UsuarioPorta usuarios;
    private final CodigosConta codigos;
    private final CorreioConta correio;
    private final ParametrosConta parametros;

    public ConfirmarTrocaEmailUsecase(UsuarioPorta usuarios, CodigosConta codigos, CorreioConta correio, ParametrosConta parametros) {
        this.usuarios = usuarios;
        this.codigos = codigos;
        this.correio = correio;
        this.parametros = parametros;
    }

    @Override
    public Void executar(Pedido p) {
        Usuario antes = usuarios.porId(p.usuarioId()).orElseThrow(CodigoInvalidoException::new).usuario();
        CodigoPorta.Codigo c = codigos.consumir(p.usuarioId(), FinalidadeCodigo.TROCA_EMAIL, p.codigo());
        if (!usuarios.trocarEmail(p.usuarioId(), c.dado())) throw new CodigoInvalidoException();
        var m = MensagensConta.emailTrocado(c.dado(), parametros.emailPrivacidade());
        correio.aviso("AVISO_EMAIL_TROCADO", p.usuarioId(), antes.email(), m.assunto(), m.texto());
        return null;
    }
}
