package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.DataLoadQueue;
import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.presentation.validation.InvalidParameterException;
import br.dev.gfmachado.nexopublico.presentation.mapping.QueriesMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.DataMapper;
import br.dev.gfmachado.nexopublico.presentation.response.DataResponse;
import br.dev.gfmachado.nexopublico.presentation.response.QueriesResponse;
import br.dev.gfmachado.nexopublico.presentation.api.AdminDataLoadsApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.DataLoadResultMapper;
import br.dev.gfmachado.nexopublico.presentation.response.QueueStateResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DataLoadResultResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Implements {@link AdminDataLoadsApi}: manual data loads (reference data, years, expenses, summaries, exports). */
@RestController
public class AdminDataLoadsController implements AdminDataLoadsApi {

    private final SynchronizationService service;
    private final ReferencesService references;
    private final DataLoadQueue queue;

    public AdminDataLoadsController(SynchronizationService service, ReferencesService references, DataLoadQueue queue) {
        this.service = service;
        this.references = references;
        this.queue = queue;
    }

    @Override
    public List<QueriesResponse.DataLoad> recent(int limit) {
        return references.recentLoads(limit).stream().map(QueriesMapper::load).toList();
    }

    @Override
    public List<DataLoadResultResponse> registrations(int term, boolean force) {
        return service.loadRegistries(term, force).stream().map(DataLoadResultMapper::toResponse).toList();
    }

    @Override
    public List<DataLoadResultResponse> year(int year, boolean force) {
        return service.loadYear(year, force).stream().map(DataLoadResultMapper::toResponse).toList();
    }

    @Override
    public DataLoadResultResponse expenses(int year) {
        return DataLoadResultMapper.toResponse(service.loadExpenses(year));
    }

    @Override
    public DataLoadResultResponse summaries(int year) {
        return DataLoadResultMapper.toResponse(service.recalculateSummaries(year));
    }

    @Override
    public List<DataResponse.DataFile> exports(int year) {
        return service.generateExports(year).stream().map(DataMapper::generated).toList();
    }

    @Override
    public ResponseEntity<QueueStateResponse> enqueue(String kind, int value, boolean force) {
        DataLoadQueue.Kind t = DataLoadQueue.kind(kind)
                .orElseThrow(
                    () -> new InvalidParameterException(
                            "tipo",
                            "tipo inválido: " + kind + " (cadastros, ano, proposicoes, eventos, votacoes, despesas ou resumos)"
                        )
                );
        if (value <= 0) throw new InvalidParameterException("valor", "valor inválido: " + value);
        return ResponseEntity.accepted().body(DataLoadResultMapper.toResponse(queue.enqueue(t, value, force)));
    }

    @Override
    public QueueStateResponse queue() {
        return DataLoadResultMapper.toResponse(queue.state());
    }

    @Override
    public QueueStateResponse cancel(long id) {
        return DataLoadResultMapper.toResponse(queue.cancel(id));
    }

    @Override
    public QueueStateResponse clearHistory() {
        return DataLoadResultMapper.toResponse(queue.clearHistory());
    }
}
