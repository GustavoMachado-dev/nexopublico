package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

/**
 * Passa a seguir um deputado, uma proposição, um tema ou as votações do Plenário. Só o que aparecer na base depois
 * disso vira alerta. Teto de itens por conta: e-mails longos demais deixam de ser lidos (spec C2, 4.1).
 */
@Component
public class FollowUsecase implements Usecase<FollowUsecase.Input, Void> {

    public static final int MAX = 50;

    public record Input(long userId, String tipo, String alvo) {}

    private final FollowPort follows;

    public FollowUsecase(FollowPort follows) {
        this.follows = follows;
    }

    @Override
    public Void execute(Input p) {
        FollowedItem item = FollowedItem.from(p.tipo(), p.alvo());
        if (follows.find(p.userId(), item.tipo(), item.alvo()).isPresent()) return null;
        if (!follows.targetExists(item.tipo(), item.alvo())) {
            throw new ResourceNotFoundException(item.tipo().name().toLowerCase(), item.alvo());
        }
        if (follows.count(p.userId()) >= MAX) {
            throw new InvalidDataException("alvo", "Você já segue o número máximo de itens. Deixe de seguir algum para continuar.");
        }
        follows.follow(p.userId(), item.tipo(), item.alvo());
        return null;
    }
}
