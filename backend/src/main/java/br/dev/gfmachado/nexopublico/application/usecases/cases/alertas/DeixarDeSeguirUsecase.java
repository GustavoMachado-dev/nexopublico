package br.dev.gfmachado.nexopublico.application.usecases.cases.alertas;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.conta.SeguimentoPorta;
import org.springframework.stereotype.Component;

/** Deixa de seguir um item; deixar de seguir o que não se segue não é erro. */
@Component
public class DeixarDeSeguirUsecase implements Usecase<DeixarDeSeguirUsecase.Pedido, Void> {

    public record Pedido(long usuarioId, String tipo, String alvo) {}

    private final SeguimentoPorta seguimentos;

    public DeixarDeSeguirUsecase(SeguimentoPorta seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Void executar(Pedido p) {
        ItemSeguido item = ItemSeguido.de(p.tipo(), p.alvo());
        seguimentos.deixarDeSeguir(p.usuarioId(), item.tipo(), item.alvo());
        return null;
    }
}
