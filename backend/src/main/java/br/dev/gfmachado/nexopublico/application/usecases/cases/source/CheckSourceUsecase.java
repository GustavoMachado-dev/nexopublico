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

/** Verifica a API e o portal de arquivos da Câmara, registra o resultado e apaga verificações com mais de 30 dias. */
@Component
public class CheckSourceUsecase implements Usecase<Void, List<SourceCheck>> {

    static final int HISTORY_DAYS = 30;
    private static final Logger log = LoggerFactory.getLogger(CheckSourceUsecase.class);

    private final SourceProbePort probe;
    private final SourceCheckPort verifications;

    public CheckSourceUsecase(SourceProbePort probe, SourceCheckPort verifications) {
        this.probe = probe;
        this.verifications = verifications;
    }

    @Override
    public List<SourceCheck> execute(Void entry) {
        List<SourceCheck> results = Arrays.stream(SourceCheck.Target.values()).map(probe::runProbe).toList();
        results.forEach(v -> {
            verifications.register(v);
            if (!v.ok()) log.warn("Câmara ({}) não respondeu como esperado: {}", v.target(), v.detail());
        });
        verifications.deleteBefore(OffsetDateTime.now().minusDays(HISTORY_DAYS));
        return results;
    }
}
