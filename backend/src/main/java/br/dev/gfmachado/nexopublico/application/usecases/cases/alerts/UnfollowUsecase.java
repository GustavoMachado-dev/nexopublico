package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

/** Stops following an item; unfollowing something not followed is not an error. */
@Component
public class UnfollowUsecase implements Usecase<UnfollowUsecase.Input, Void> {

    public record Input(long userId, String kind, String target) {}

    private final FollowPort follows;

    public UnfollowUsecase(FollowPort follows) {
        this.follows = follows;
    }

    @Override
    public Void execute(Input p) {
        FollowedItem item = FollowedItem.from(p.kind(), p.target());
        follows.unfollow(p.userId(), item.kind(), item.target());
        return null;
    }
}
