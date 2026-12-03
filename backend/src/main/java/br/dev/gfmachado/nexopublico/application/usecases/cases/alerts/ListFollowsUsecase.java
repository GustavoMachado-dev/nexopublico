package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Lists what the account follows, each item with its recent news, shown on the site (there are no alert
 * e-mails).
 */
@Component
public class ListFollowsUsecase implements Usecase<Long, ListFollowsUsecase.Following> {

    public record Following(AlertFrequency frequency, List<Follow> items, int max) {}

    private final FollowPort follows;

    public ListFollowsUsecase(FollowPort follows) {
        this.follows = follows;
    }

    /** Reads the account's followed items and the news of each one, with the cap from FollowUsecase. */
    @Override
    public Following execute(Long userId) {
        return new Following(follows.frequency(userId), follows.list(userId), FollowUsecase.MAX);
    }
}
