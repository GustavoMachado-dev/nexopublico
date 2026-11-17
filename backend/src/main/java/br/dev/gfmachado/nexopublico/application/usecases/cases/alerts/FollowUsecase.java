package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

/**
 * Starts following a deputy, a legislative proposal, a topic or the Plenary voting events. Only what appears in the
 * database after that becomes an alert. Cap of items per account: e-mails that are too long stop being read (spec C2,
 * 4.1).
 */
@Component
public class FollowUsecase implements Usecase<FollowUsecase.Input, Void> {

    public static final int MAX = 50;

    public record Input(long userId, String kind, String target) {}

    private final FollowPort follows;

    public FollowUsecase(FollowPort follows) {
        this.follows = follows;
    }

    @Override
    public Void execute(Input p) {
        FollowedItem item = FollowedItem.from(p.kind(), p.target());
        if (follows.find(p.userId(), item.kind(), item.target()).isPresent()) return null;
        if (!follows.targetExists(item.kind(), item.target())) {
            throw new ResourceNotFoundException(item.kind().code().toLowerCase(), item.target());
        }
        if (follows.count(p.userId()) >= MAX) {
            throw new InvalidDataException("alvo", "Você já segue o número máximo de itens. Deixe de seguir algum para continuar.");
        }
        follows.follow(p.userId(), item.kind(), item.target());
        return null;
    }
}
