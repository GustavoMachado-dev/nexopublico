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

@RestController
public class InternalController implements InternalApi {

    private final VisitsService visitas;
    private final ReferencesService references;

    public InternalController(VisitsService visitas, ReferencesService references) {
        this.visitas = visitas;
        this.references = references;
    }

    @Override
    public ResponseEntity<Void> recordVisit(Visit visit) {
        visitas.register(new RecordVisitUsecase.Input(Dates.hoje(), visit.ip(), visit.userAgent(), visit.referer(),
                visit.tipo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> recordAccess(Access access) {
        visitas.recordAccess(new RecordFileAccessUsecase.Input(Dates.hoje(), access.tipo(), access.detalhe(),
                access.userAgent()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public IndexResponse.Summary indice() {
        return IndexMapper.resumo(references.indice());
    }

    @Override
    public IndexResponse.Page indice(String tipo, int pagina) {
        IndexKind t = IndexKind.fromPath(tipo).orElseThrow(() -> new ResourceNotFoundException("tipo do índice", tipo));
        return IndexMapper.pagina(t, pagina, references.indice(t, pagina));
    }
}
