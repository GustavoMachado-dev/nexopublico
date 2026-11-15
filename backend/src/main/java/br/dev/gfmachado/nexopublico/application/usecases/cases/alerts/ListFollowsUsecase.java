package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

import java.util.List;

/** O que a conta segue e a frequência dos alertas. */
@Component
public class ListFollowsUsecase implements Usecase<Long, ListFollowsUsecase.Following> {

    public record Following(AlertFrequency frequencia, List<Follow> itens, int maximo) {}

    private final FollowPort follows;

    public ListFollowsUsecase(FollowPort follows) {
        this.follows = follows;
    }

    @Override
    public Following execute(Long userId) {
        return new Following(follows.frequencia(userId), follows.list(userId), FollowUsecase.MAX);
    }
}
