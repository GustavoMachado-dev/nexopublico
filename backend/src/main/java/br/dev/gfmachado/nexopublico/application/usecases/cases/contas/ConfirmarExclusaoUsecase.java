package br.dev.gfmachado.nexopublico.application.usecases.cases.contas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.FinalidadeCodigo;
import br.dev.gfmachado.nexopublico.core.port.conta.UsuarioPorta;
import org.springframework.stereotype.Component;

/**
 * Exclui a conta com o código: apaga o usuário e, em cascata, sessões, códigos e tentativas. Os registros de envio
 * de e-mail ficam sem o vínculo com o usuário (ON DELETE SET NULL) e saem na limpeza de 90 dias.
 */
@Component
public class ConfirmarExclusaoUsecase implements Usecase<ConfirmarExclusaoUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String codigo) {}

    private final CodigosConta codigos;
    private final UsuarioPorta usuarios;

    public ConfirmarExclusaoUsecase(CodigosConta codigos, UsuarioPorta usuarios) {
        this.codigos = codigos;
        this.usuarios = usuarios;
    }

    @Override
    public Void executar(Pedido p) {
        codigos.consumir(p.usuarioId(), FinalidadeCodigo.EXCLUSAO, p.codigo());
        usuarios.excluir(p.usuarioId());
        return null;
    }
}
