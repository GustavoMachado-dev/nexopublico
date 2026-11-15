package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.model.AlertFrequency;
import br.dev.gfmachado.nexopublico.core.model.AccountParameters;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import br.dev.gfmachado.nexopublico.core.rule.UnsubscribeToken;
import org.springframework.stereotype.Component;

/**
 * Unsubscribe de um clique, pelo link do e-mail (sem sessão): desliga os alertas da conta. Os itens seguidos
 * continuam na conta, e a pessoa pode religar os alertas em Minha conta.
 */
@Component
public class UnsubscribeUsecase implements Usecase<UnsubscribeUsecase.Input, Void> {

    public record Input(long usuarioId, String token) {}

    private final FollowPort seguimentos;
    private final AccountParameters parametros;

    public UnsubscribeUsecase(FollowPort seguimentos, AccountParameters parametros) {
        this.seguimentos = seguimentos;
        this.parametros = parametros;
    }

    @Override
    public Void executar(Input p) {
        if (!UnsubscribeToken.confere(parametros.segredoCodigos(), p.usuarioId(), p.token())) {
            throw new InvalidDataException("token", "Link inválido.");
        }
        seguimentos.definirFrequencia(p.usuarioId(), AlertFrequency.NENHUMA);
        return null;
    }
}
