package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.usecases.cases.source.FindSourceStatusUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.source.CheckSourceUsecase;
import br.dev.gfmachado.nexopublico.core.model.SourceCheck;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Chamber availability and data load status, for the site notice. */
@Service
public class SourceService {

    private final CheckSourceUsecase verify;
    private final FindSourceStatusUsecase situation;

    /** Receives the source check and the source status use cases. */
    public SourceService(CheckSourceUsecase verify, FindSourceStatusUsecase situation) {
        this.verify = verify;
        this.situation = situation;
    }

    /** Network calls outside a transaction; each record is its own command. */
    public List<SourceCheck> verify() {
        return verify.execute(null);
    }

    /** Source status for the site notice, read-only. */
    @Transactional(readOnly = true, timeout = 10)
    public ReferenceQueries.SourceStatus situation() {
        return situation.execute(null);
    }
}
