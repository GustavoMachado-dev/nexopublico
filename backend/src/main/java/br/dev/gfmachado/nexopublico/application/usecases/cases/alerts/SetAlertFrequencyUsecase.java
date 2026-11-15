package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

@Component
public class SetAlertFrequencyUsecase implements Usecase<SetAlertFrequencyUsecase.Input, Void> {

    public record Input(long userId, String frequencia) {}

    private final FollowPort follows;

    public SetAlertFrequencyUsecase(FollowPort follows) {
        this.follows = follows;
    }

    @Override
    public Void execute(Input p) {
        AlertFrequency f;
        try {
            f = AlertFrequency.valueOf(p.frequencia() == null ? "" : p.frequencia().strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException("frequencia", "Selecione a frequência.");
        }
        follows.setFrequency(p.userId(), f);
        return null;
    }
}
