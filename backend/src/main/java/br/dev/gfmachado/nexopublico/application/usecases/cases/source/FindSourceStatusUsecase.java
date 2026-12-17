package br.dev.gfmachado.nexopublico.application.usecases.cases.source;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.port.DataCoveragePort;
import br.dev.gfmachado.nexopublico.core.port.SourceCheckPort;
import br.dev.gfmachado.nexopublico.core.port.query.ReferencesQueryPort;
import br.dev.gfmachado.nexopublico.core.rule.DataCoverage;
import br.dev.gfmachado.nexopublico.core.rule.SourceStatus;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * Source status for the site notice: whether the Chamber responds, how recent the displayed
 * data is, which files had their data load rejected or changed header and which years are still missing.
 */
@Component
public class FindSourceStatusUsecase implements Usecase<Void, ReferenceQueries.SourceStatus> {

    /** Assessment window: one hour of checks every 5 minutes. */
    static final int WINDOW = 12;

    /** Time zone of the Chamber's calendar, for the missing years. */
    static final ZoneId BRASILIA = ZoneId.of("America/Sao_Paulo");

    private final SourceCheckPort verifications;
    private final ReferencesQueryPort references;
    private final DataCoveragePort coverage;

    /** Receives the check store, the reference queries with the data load status and the data coverage. */
    public FindSourceStatusUsecase(SourceCheckPort verifications, ReferencesQueryPort references, DataCoveragePort coverage) {
        this.verifications = verifications;
        this.references = references;
        this.coverage = coverage;
    }

    /** Assesses the API and the file portal at the same moment, alongside the data load status. */
    @Override
    public ReferenceQueries.SourceStatus execute(Void entry) {
        OffsetDateTime now = OffsetDateTime.now();
        ReferenceQueries.DataLoadsStatus loads = references.loadsStatus();
        DataCoverage.Gap gap = DataCoverage.missing(
            now.atZoneSameInstant(BRASILIA).toLocalDate(),
            coverage.loadedTerms(),
            coverage.loadedYears()
        );

        return new ReferenceQueries.SourceStatus(
            state(SourceCheck.Target.API, now),
            state(SourceCheck.Target.FILES, now),
            loads.dataUpdatedAt(),
            loads.rejections(),
            loads.warnings(),
            gap.years()
        );
    }

    /**
     * State of a target over the last {@value #WINDOW} checks. The fields of the last check and of
     * the last good response are null when there is none.
     */
    private ReferenceQueries.TargetState state(SourceCheck.Target target, OffsetDateTime now) {
        List<SourceCheck> recent = verifications.recent(target, WINDOW);
        SourceStatus.Result r = SourceStatus.evaluate(recent, now);

        // The last good response may be older than the window (e.g. down for hours).
        SourceCheck ok = (r.lastOk() != null
            ? r.lastOk()
            : verifications.lastOk(target).orElse(null)
        );
        SourceCheck last = r.last();

        return new ReferenceQueries.TargetState(
            r.state().code(),
            r.since(),
            last == null ? null : last.verifiedAt(),
            last == null ? null : last.latencyMs(),
            last == null ? null : last.detail(),
            ok == null ? null : ok.verifiedAt(),
            ok == null ? null : ok.publishedAt()
        );
    }
}
