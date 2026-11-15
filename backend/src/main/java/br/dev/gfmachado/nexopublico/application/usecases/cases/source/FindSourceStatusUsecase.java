package br.dev.gfmachado.nexopublico.application.usecases.cases.source;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.SourceCheckPort;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.SourceStatus;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Situação da fonte para o aviso do site: se a Câmara responde, até quando vão os dados exibidos e quais
 * arquivos tiveram a carga recusada ou mudaram de cabeçalho.
 */
@Component
public class FindSourceStatusUsecase implements Usecase<Void, ReferenceQueries.SourceStatus> {

    /** Janela da avaliação: uma hora de verificações a cada 5 minutos. */
    static final int WINDOW = 12;

    private final SourceCheckPort verifications;
    private final ReferencesQueryPort references;

    public FindSourceStatusUsecase(SourceCheckPort verifications, ReferencesQueryPort references) {
        this.verifications = verifications;
        this.references = references;
    }

    @Override
    public ReferenceQueries.SourceStatus execute(Void entry) {
        OffsetDateTime now = OffsetDateTime.now();
        ReferenceQueries.DataLoadsStatus cargas = references.loadsStatus();
        return new ReferenceQueries.SourceStatus(estado(SourceCheck.Target.API, now),
                estado(SourceCheck.Target.ARQUIVOS, now), cargas.dadosAtualizadosEm(), cargas.recusas(),
                cargas.avisos());
    }

    private ReferenceQueries.TargetState estado(SourceCheck.Target alvo, OffsetDateTime now) {
        List<SourceCheck> recent = verifications.recent(alvo, WINDOW);
        SourceStatus.Result r = SourceStatus.evaluate(recent, now);
        // A última resposta boa pode ser mais antiga que a janela (ex.: fora do ar há horas).
        SourceCheck ok = r.lastOk() != null ? r.lastOk() : verifications.lastOk(alvo).orElse(null);
        SourceCheck last = r.last();
        return new ReferenceQueries.TargetState(r.estado().name(), r.desde(),
                last == null ? null : last.verifiedAt(), last == null ? null : last.latenciaMs(),
                last == null ? null : last.detalhe(), ok == null ? null : ok.verifiedAt(),
                ok == null ? null : ok.publicadoEm());
    }
}
