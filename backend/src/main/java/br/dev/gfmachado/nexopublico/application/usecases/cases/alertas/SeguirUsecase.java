package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DadoInvalidoException;
import br.dev.gfmachado.nexopublico.core.exception.RecursoNaoEncontradoException;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import org.springframework.stereotype.Component;

/**
 * Passa a seguir um deputado, uma proposição, um tema ou as votações do Plenário. Só o que aparecer na base depois
 * disso vira alerta. Teto de itens por conta: e-mails longos demais deixam de ser lidos (spec C2, 4.1).
 */
@Component
public class SeguirUsecase implements Usecase<SeguirUsecase.Pedido, Void> {

    public static final int MAXIMO = 50;

    public record Pedido(long usuarioId, String tipo, String alvo) {}

    private final SeguimentoPorta seguimentos;

    public SeguirUsecase(SeguimentoPorta seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Void executar(Pedido p) {
        ItemSeguido item = ItemSeguido.de(p.tipo(), p.alvo());
        if (seguimentos.buscar(p.usuarioId(), item.tipo(), item.alvo()).isPresent()) return null;
        if (!seguimentos.alvoExiste(item.tipo(), item.alvo())) {
            throw new RecursoNaoEncontradoException(item.tipo().name().toLowerCase(), item.alvo());
        }
        if (seguimentos.contar(p.usuarioId()) >= MAXIMO) {
            throw new DadoInvalidoException("alvo", "Você já segue o número máximo de itens. Deixe de seguir algum para continuar.");
        }
        seguimentos.seguir(p.usuarioId(), item.tipo(), item.alvo());
        return null;
    }
}
