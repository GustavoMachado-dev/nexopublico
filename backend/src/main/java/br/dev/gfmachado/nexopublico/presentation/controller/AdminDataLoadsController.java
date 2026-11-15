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
    private final ReferencesService referencias;
    private final DataLoadQueue fila;

    public AdminDataLoadsController(SynchronizationService service, ReferencesService referencias, DataLoadQueue fila) {
        this.service = service;
        this.referencias = referencias;
        this.fila = fila;
    }

    @Override
    public List<QueriesResponse.DataLoad> recentes(int limite) {
        return referencias.cargasRecentes(limite).stream().map(QueriesMapper::carga).toList();
    }

    @Override
    public List<DataLoadResultResponse> cadastros(int legislatura, boolean forcar) {
        return service.carregarCadastros(legislatura, forcar).stream().map(DataLoadResultMapper::toResponse).toList();
    }

    @Override
    public List<DataLoadResultResponse> ano(int ano, boolean forcar) {
        return service.carregarAno(ano, forcar).stream().map(DataLoadResultMapper::toResponse).toList();
    }

    @Override
    public DataLoadResultResponse despesas(int ano) {
        return DataLoadResultMapper.toResponse(service.carregarDespesas(ano));
    }

    @Override
    public DataLoadResultResponse resumos(int ano) {
        return DataLoadResultMapper.toResponse(service.recalcularResumos(ano));
    }

    @Override
    public List<DataResponse.DataFile> exportacoes(int ano) {
        return service.gerarExportacoes(ano).stream().map(DataMapper::gerado).toList();
    }

    @Override
    public ResponseEntity<QueueStateResponse> enfileirar(String tipo, int valor, boolean forcar) {
        DataLoadQueue.Kind t = DataLoadQueue.tipo(tipo)
                .orElseThrow(() -> new InvalidParameterException("tipo", "tipo inválido: " + tipo + " (cadastros, ano, despesas ou resumos)"));
        if (valor <= 0) throw new InvalidParameterException("valor", "valor inválido: " + valor);
        return ResponseEntity.accepted().body(DataLoadResultMapper.toResponse(fila.enfileirar(t, valor, forcar)));
    }

    @Override
    public QueueStateResponse fila() {
        return DataLoadResultMapper.toResponse(fila.estado());
    }

    @Override
    public QueueStateResponse cancelar(long id) {
        return DataLoadResultMapper.toResponse(fila.cancelar(id));
    }

    @Override
    public QueueStateResponse limparHistorico() {
        return DataLoadResultMapper.toResponse(fila.limparHistorico());
    }
}
