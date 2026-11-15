package br.dev.gfmachado.nexopublico.application.usecases.cases.alerts;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.InvalidDataException;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.port.account.FollowPort;
import org.springframework.stereotype.Component;

/**
 * Passa a seguir um deputado, uma proposição, um tema ou as votações do Plenário. Só o que aparecer na base depois
 * disso vira alerta. Teto de itens por conta: e-mails longos demais deixam de ser lidos (spec C2, 4.1).
 */
@Component
public class FollowUsecase implements Usecase<FollowUsecase.Input, Void> {

    public static final int MAXIMO = 50;

    public record Input(long usuarioId, String tipo, String alvo) {}

    private final FollowPort seguimentos;

    public FollowUsecase(FollowPort seguimentos) {
        this.seguimentos = seguimentos;
    }

    @Override
    public Void executar(Input p) {
        FollowedItem item = FollowedItem.de(p.tipo(), p.alvo());
        if (seguimentos.buscar(p.usuarioId(), item.tipo(), item.alvo()).isPresent()) return null;
        if (!seguimentos.alvoExiste(item.tipo(), item.alvo())) {
            throw new ResourceNotFoundException(item.tipo().name().toLowerCase(), item.alvo());
        }
        if (seguimentos.contar(p.usuarioId()) >= MAXIMO) {
            throw new InvalidDataException("alvo", "Você já segue o número máximo de itens. Deixe de seguir algum para continuar.");
        }
        seguimentos.seguir(p.usuarioId(), item.tipo(), item.alvo());
        return null;
    }
}
