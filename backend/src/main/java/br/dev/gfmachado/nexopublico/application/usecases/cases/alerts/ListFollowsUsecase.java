package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** What the account follows and the alert frequency. */
@Component
public class ListFollowsUsecase implements Usecase<Long, ListFollowsUsecase.Following> {

    public record Following(AlertFrequency frequency, List<Follow> items, int max) {}

    private final FollowPort follows;

    public ListFollowsUsecase(FollowPort follows) {
        this.follows = follows;
    }

    @Override
    public Following execute(Long userId) {
        return new Following(follows.frequency(userId), follows.list(userId), FollowUsecase.MAX);
    }
}
