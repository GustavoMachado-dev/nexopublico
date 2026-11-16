package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import br.dev.gfmachado.nexopublico.core.rule.UnsubscribeToken;
import org.springframework.stereotype.Component;

/**
 * One-click unsubscribe, through the e-mail link (no session): turns off the account's alerts. The followed items
 * remain in the account, and the person can turn the alerts back on in "Minha conta".
 */
@Component
public class UnsubscribeUsecase implements Usecase<UnsubscribeUsecase.Input, Void> {

    public record Input(long userId, String token) {}

    private final FollowPort follows;
    private final AccountParameters parameters;

    public UnsubscribeUsecase(FollowPort follows, AccountParameters parameters) {
        this.follows = follows;
        this.parameters = parameters;
    }

    @Override
    public Void execute(Input p) {
        if (!UnsubscribeToken.matches(parameters.codesSecret(), p.userId(), p.token())) {
            throw new InvalidDataException("token", "Link inválido.");
        }
        follows.setFrequency(p.userId(), AlertFrequency.NENHUMA);
        return null;
    }
}
