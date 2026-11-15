package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.FilaDeCargas;
import br.dev.gfmachado.nexopublico.application.service.ReferenciasService;
import br.dev.gfmachado.nexopublico.application.service.SincronizacaoService;
import br.dev.gfmachado.nexopublico.presentation.validation.ParametroInvalidoException;
import br.dev.gfmachado.nexopublico.presentation.mapping.ConsultasMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.DadosMapper;
import br.dev.gfmachado.nexopublico.presentation.response.DadosResponse;
import br.dev.gfmachado.nexopublico.presentation.response.ConsultasResponse;
import br.dev.gfmachado.nexopublico.presentation.api.AdminCargasApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.ResultadoCargaMapper;
import br.dev.gfmachado.nexopublico.presentation.response.EstadoFilaResponse;
import br.dev.gfmachado.nexopublico.presentation.response.ResultadoCargaResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AdminCargasController implements AdminCargasApi {

    private final SincronizacaoService service;
    private final ReferenciasService referencias;
    private final FilaDeCargas fila;

    public AdminCargasController(SincronizacaoService service, ReferenciasService referencias, FilaDeCargas fila) {
        this.service = service;
        this.referencias = referencias;
        this.fila = fila;
    }

    @Override
    public List<ConsultasResponse.Carga> recentes(int limite) {
        return referencias.cargasRecentes(limite).stream().map(ConsultasMapper::carga).toList();
    }

    @Override
    public List<ResultadoCargaResponse> cadastros(int legislatura, boolean forcar) {
        return service.carregarCadastros(legislatura, forcar).stream().map(ResultadoCargaMapper::toResponse).toList();
    }

    @Override
    public List<ResultadoCargaResponse> ano(int ano, boolean forcar) {
        return service.carregarAno(ano, forcar).stream().map(ResultadoCargaMapper::toResponse).toList();
    }

    @Override
    public ResultadoCargaResponse despesas(int ano) {
        return ResultadoCargaMapper.toResponse(service.carregarDespesas(ano));
    }

    @Override
    public ResultadoCargaResponse resumos(int ano) {
        return ResultadoCargaMapper.toResponse(service.recalcularResumos(ano));
    }

    @Override
    public List<DadosResponse.Arquivo> exportacoes(int ano) {
        return service.gerarExportacoes(ano).stream().map(DadosMapper::gerado).toList();
    }

    @Override
    public ResponseEntity<EstadoFilaResponse> enfileirar(String tipo, int valor, boolean forcar) {
        FilaDeCargas.Tipo t = FilaDeCargas.tipo(tipo)
                .orElseThrow(() -> new ParametroInvalidoException("tipo", "tipo inválido: " + tipo + " (cadastros, ano, despesas ou resumos)"));
        if (valor <= 0) throw new ParametroInvalidoException("valor", "valor inválido: " + valor);
        return ResponseEntity.accepted().body(ResultadoCargaMapper.toResponse(fila.enfileirar(t, valor, forcar)));
    }

    @Override
    public EstadoFilaResponse fila() {
        return ResultadoCargaMapper.toResponse(fila.estado());
    }

    @Override
    public EstadoFilaResponse cancelar(long id) {
        return ResultadoCargaMapper.toResponse(fila.cancelar(id));
    }

    @Override
    public EstadoFilaResponse limparHistorico() {
        return ResultadoCargaMapper.toResponse(fila.limparHistorico());
    }
}
