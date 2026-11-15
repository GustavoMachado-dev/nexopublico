package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

@Component
public class SetAlertFrequencyUsecase implements Usecase<SetAlertFrequencyUsecase.Input, Void> {

    public record Input(long usuarioId, String frequencia) {}

    private final FollowPort seguimentos;

    public SetAlertFrequencyUsecase(FollowPort seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Void executar(Input p) {
        AlertFrequency f;
        try {
            f = AlertFrequency.valueOf(p.frequencia() == null ? "" : p.frequencia().strip().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new InvalidDataException("frequencia", "Selecione a frequência.");
        }
        seguimentos.definirFrequencia(p.usuarioId(), f);
        return null;
    }
}
