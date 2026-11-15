package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

/** Deixa de seguir um item; deixar de seguir o que não se segue não é erro. */
@Component
public class UnfollowUsecase implements Usecase<UnfollowUsecase.Input, Void> {

    public record Input(long usuarioId, String tipo, String alvo) {}

    private final FollowPort seguimentos;

    public UnfollowUsecase(FollowPort seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Void executar(Input p) {
        FollowedItem item = FollowedItem.de(p.tipo(), p.alvo());
        seguimentos.deixarDeSeguir(p.usuarioId(), item.tipo(), item.alvo());
        return null;
    }
}
