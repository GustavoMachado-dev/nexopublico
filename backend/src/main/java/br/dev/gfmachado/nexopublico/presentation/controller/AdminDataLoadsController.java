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
    public List<QueriesResponse.DataLoad> recent(int limite) {
        return references.recentLoads(limite).stream().map(QueriesMapper::carga).toList();
    }

    @Override
    public List<DataLoadResultResponse> cadastros(int legislatura, boolean forcar) {
        return service.loadRegistries(legislatura, forcar).stream().map(DataLoadResultMapper::toResponse).toList();
    }

    @Override
    public List<DataLoadResultResponse> ano(int ano, boolean forcar) {
        return service.loadYear(ano, forcar).stream().map(DataLoadResultMapper::toResponse).toList();
    }

    @Override
    public DataLoadResultResponse despesas(int ano) {
        return DataLoadResultMapper.toResponse(service.loadExpenses(ano));
    }

    @Override
    public DataLoadResultResponse summaries(int ano) {
        return DataLoadResultMapper.toResponse(service.recalculateSummaries(ano));
    }

    @Override
    public List<DataResponse.DataFile> exports(int ano) {
        return service.generateExports(ano).stream().map(DataMapper::generated).toList();
    }

    @Override
    public ResponseEntity<QueueStateResponse> enqueue(String tipo, int valor, boolean forcar) {
        DataLoadQueue.Kind t = DataLoadQueue.tipo(tipo)
                .orElseThrow(() -> new InvalidParameterException("tipo", "tipo inválido: " + tipo + " (cadastros, ano, despesas ou resumos)"));
        if (valor <= 0) throw new InvalidParameterException("valor", "valor inválido: " + valor);
        return ResponseEntity.accepted().body(DataLoadResultMapper.toResponse(queue.enqueue(t, valor, forcar)));
    }

    @Override
    public QueueStateResponse queue() {
        return DataLoadResultMapper.toResponse(queue.estado());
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
