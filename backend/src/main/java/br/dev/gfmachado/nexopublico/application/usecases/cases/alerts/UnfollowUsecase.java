package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

/** Stops following an item; unfollowing something not followed is not an error. */
@Component
public class UnfollowUsecase implements Usecase<UnfollowUsecase.Input, Void> {

    /** Identifies the signed-in user and carries the kind and target of the item, not yet validated. */
    public record Input(
        long userId,
        String kind,
        String target
    ) {}

    private final FollowPort follows;

    /** Uses the follow port to remove the follow. */
    public UnfollowUsecase(FollowPort follows) {
        this.follows = follows;
    }

    /**
     * Validates the item before removing the follow.
     *
     * @throws br.dev.gfmachado.nexopublico.core.exception.InvalidDataException (400) when the item is invalid
     */
    @Override
    public Void execute(Input p) {
        FollowedItem item = FollowedItem.from(p.kind(), p.target());

        follows.unfollow(
            p.userId(),
            item.kind(),
            item.target()
        );

        return null;
    }
}
