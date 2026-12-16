package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.application.service.VisitsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordFileAccessUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visits.RecordVisitUsecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.IndexKind;
import br.dev.gfmachado.nexopublico.presentation.api.InternalApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import br.dev.gfmachado.nexopublico.presentation.mapping.IndexMapper;
import br.dev.gfmachado.nexopublico.presentation.response.IndexResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

/** Implements InternalApi: visit and file access counting, and the sitemap index, for the site's server. */
@RestController
public class InternalController implements InternalApi {

    private final VisitsService visits;
    private final ReferencesService references;

    /** Receives the visits service and the references service with the sitemap index. */
    public InternalController(VisitsService visits, ReferencesService references) {
        this.visits = visits;
        this.references = references;
    }

    /** Records a page view, and a visit when it is the browser's first of the day. */
    @Override
    public ResponseEntity<Void> recordVisit(Visit visit) {
        visits.register(
            new RecordVisitUsecase.Input(
                Dates.today(),
                visit.ip(),
                visit.userAgent(),
                visit.referer(),
                visit.kind()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /** Counts a file request reported by the site's server. */
    @Override
    public ResponseEntity<Void> recordAccess(Access access) {
        visits.recordAccess(
            new RecordFileAccessUsecase.Input(
                Dates.today(),
                access.kind(),
                access.detail(),
                access.userAgent()
            )
        );
        return ResponseEntity.noContent().build();
    }

    /** Summary of the sitemap index: each kind with its total and last update. */
    @Override
    public IndexResponse.Summary index() {
        return IndexMapper.summary(references.index());
    }

    /** One page of the sitemap index for a kind; 404 when the kind is unknown. */
    @Override
    public IndexResponse.Page index(String kind, int page) {
        IndexKind t = IndexKind.fromPath(kind)
            .orElseThrow(
                () -> new ResourceNotFoundException(
                    "tipo do índice",
                    kind
                )
            );
        return IndexMapper.page(
            t,
            page,
            references.index(t, page)
        );
    }
}
