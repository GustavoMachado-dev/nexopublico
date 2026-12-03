package br.dev.gfmachado.nexopublico.application.usecases.cases.source;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.port.SourceProbePort;
import br.dev.gfmachado.nexopublico.core.port.SourceCheckPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

/** Checks the Chamber's API and file portal, records the result and deletes checks older than 30 days. */
@Component
public class CheckSourceUsecase implements Usecase<Void, List<SourceCheck>> {

    /** Days of checks kept. */
    static final int HISTORY_DAYS = 30;

    private static final Logger log = LoggerFactory.getLogger(CheckSourceUsecase.class);

    private final SourceProbePort probe;
    private final SourceCheckPort verifications;

    /** Receives the probe of the Chamber's services and the check store. */
    public CheckSourceUsecase(SourceProbePort probe, SourceCheckPort verifications) {
        this.probe = probe;
        this.verifications = verifications;
    }

    /** Probes every target, in the order of SourceCheck.Target, and logs each unexpected response. */
    @Override
    public List<SourceCheck> execute(Void entry) {
        List<SourceCheck> results = (Arrays.stream(SourceCheck.Target.values())
            .map(probe::runProbe)
            .toList()
        );

        results.forEach(v -> {
            verifications.register(v);
            if (!v.ok()) {
                log.warn(
                    "Chamber ({}) did not respond as expected: {}",
                    v.target(),
                    v.detail()
                );
            }
        });

        verifications.deleteBefore(OffsetDateTime.now().minusDays(HISTORY_DAYS));
        return results;
    }
}
