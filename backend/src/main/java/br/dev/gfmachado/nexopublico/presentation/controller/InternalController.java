package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.application.service.VisitsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RecordFileAccessUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.visitas.RecordVisitUsecase;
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
    private final ReferencesService referencias;

    public InternalController(VisitsService visitas, ReferencesService referencias) {
        this.visitas = visitas;
        this.referencias = referencias;
    }

    @Override
    public ResponseEntity<Void> registrarVisita(Visit visita) {
        visitas.registrar(new RecordVisitUsecase.Input(Dates.hoje(), visita.ip(), visita.userAgent(), visita.referer(),
                visita.tipo()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public ResponseEntity<Void> registrarAcesso(Access acesso) {
        visitas.registrarAcesso(new RecordFileAccessUsecase.Input(Dates.hoje(), acesso.tipo(), acesso.detalhe(),
                acesso.userAgent()));
        return ResponseEntity.noContent().build();
    }

    @Override
    public IndexResponse.Summary indice() {
        return IndexMapper.resumo(referencias.indice());
    }

    @Override
    public IndexResponse.Page indice(String tipo, int pagina) {
        IndexKind t = IndexKind.doCaminho(tipo).orElseThrow(() -> new ResourceNotFoundException("tipo do índice", tipo));
        return IndexMapper.pagina(t, pagina, referencias.indice(t, pagina));
    }
}
