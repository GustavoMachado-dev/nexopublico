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

    private final FollowPort seguimentos;

    public ListFollowsUsecase(FollowPort seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Following executar(Long usuarioId) {
        return new Following(seguimentos.frequencia(usuarioId), seguimentos.listar(usuarioId), FollowUsecase.MAXIMO);
    }
}
