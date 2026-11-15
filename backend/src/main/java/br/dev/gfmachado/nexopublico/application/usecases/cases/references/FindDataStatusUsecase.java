package br.dev.gfmachado.nexopublico.application.usecases.cases.references;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import org.springframework.stereotype.Component;

/** Quando cada conjunto de dados foi atualizado e quanto há no banco. */
@Component
public class FindDataStatusUsecase implements Usecase<Void, ReferenceQueries.DataStatus> {

    private final ReferencesQueryPort porta;

    public FindDataStatusUsecase(ReferencesQueryPort porta) {
        this.porta = porta;
    }

    @Override
    public ReferenceQueries.DataStatus executar(Void entrada) {
        return porta.situacaoDados();
    }
}
