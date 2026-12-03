package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Starts following a deputy, a legislative proposal, a topic or the Plenary voting events.
 * Only what appears in the database after that becomes an alert. The number of items per
 * account is capped: emails that are too long stop being read (spec C2, 4.1).
 */
@Component
public class FollowUsecase implements Usecase<FollowUsecase.Input, Void> {

    /** Maximum number of items an account can follow. */
    public static final int MAX = 50;

    /** Identifies the signed-in user and carries the kind and target of the item, not yet validated. */
    public record Input(
        long userId,
        String kind,
        String target
    ) {}

    private final FollowPort follows;

    /** Uses the follow port to check and record follows. */
    public FollowUsecase(FollowPort follows) {
        this.follows = follows;
    }

    /**
     * Validates the item before checking that its target exists. The port checks the cap and
     * records the follow under a lock on the account. Following an item already followed changes
     * nothing.
     *
     * @throws InvalidDataException (400) when the item is invalid or the account already follows
     *     {@value #MAX} items
     * @throws ResourceNotFoundException (404) when the target does not exist in the database
     */
    @Override
    public Void execute(Input p) {
        FollowedItem item = FollowedItem.from(p.kind(), p.target());

        if (follows.find(p.userId(), item.kind(), item.target()).isPresent()) {
            return null;
        }

        if (!follows.targetExists(item.kind(), item.target())) {
            throw new ResourceNotFoundException(
                item.kind().code().toLowerCase(Locale.ROOT),
                item.target()
            );
        }

        boolean followed = follows.follow(
            p.userId(),
            item.kind(),
            item.target(),
            MAX
        );

        if (!followed) {
            throw new InvalidDataException(
                "alvo",
                "Você já segue o número máximo de itens. Deixe de seguir algum para continuar."
            );
        }

        return null;
    }
}
