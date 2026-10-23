package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.DeputadosService;
import br.dev.gfmachado.nexopublico.application.service.ReferenciasService;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.presentation.api.DeputadosApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes;
import br.dev.gfmachado.nexopublico.presentation.mapping.DeputadosMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.GastosDeputadoMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Paginacao;
import br.dev.gfmachado.nexopublico.presentation.request.ConsultasRequest;
import br.dev.gfmachado.nexopublico.presentation.request.GastosDeputadoRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputadosResponse;
import br.dev.gfmachado.nexopublico.presentation.response.GastosDeputadoResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PaginaResponse;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class DeputadosController implements DeputadosApi {

    private final DeputadosService service;
    private final ReferenciasService referencias;
    private final GastosDeputadoMapper gastosMapper;

    public DeputadosController(DeputadosService service, ReferenciasService referencias,
                               GastosDeputadoMapper gastosMapper) {
        this.service = service;
        this.referencias = referencias;
        this.gastosMapper = gastosMapper;
    }

    @Override
    public PaginaResponse<DeputadosResponse.Listagem> listar(ConsultasRequest.Deputados request) {
        return Conversoes.pagina(service.listar(DeputadosMapper.filtro(request, referencias.legislaturaAtual())),
                DeputadosMapper::listagem);
    }

    @Override
    public DeputadosResponse.Perfil perfil(int id, Integer legislatura) {
        return DeputadosMapper.perfil(service.perfil(id, legislatura));
    }

    @Override
    public GastosDeputadoResponse gastos(int id, GastosDeputadoRequest request) {
        return gastosMapper.toResponse(service.buscarGastos(gastosMapper.toDto(id, request)));
    }

    @Override
    public PaginaResponse<DeputadosResponse.Voto> votacoes(int id, ConsultasRequest.VotosDeputado r) {
        return Conversoes.pagina(service.votos(new DeputadosConsulta.FiltroVotos(id, r.ano(),
                        Boolean.TRUE.equals(r.divergencias()), Paginacao.pagina(r.pagina()), Paginacao.itens(r.itens()))),
                DeputadosMapper::voto);
    }

    @Override
    public PaginaResponse<DeputadosResponse.Autoria> proposicoes(int id, ConsultasRequest.ProposicoesDeputado r) {
        return Conversoes.pagina(service.proposicoes(new DeputadosConsulta.FiltroAutorias(id, r.tipo(), r.proponente(),
                        Paginacao.pagina(r.pagina()), Paginacao.itens(r.itens()))),
                DeputadosMapper::autoria);
    }

    @Override
    public DeputadosResponse.Atuacao atuacao(int id, Integer legislatura) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return DeputadosMapper.atuacao(service.atuacao(id, leg), leg);
    }

    @Override
    public DeputadosResponse.Distribuicao distribuicao(Integer legislatura) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return DeputadosMapper.distribuicao(service.distribuicao(leg));
    }

    @Override
    public List<DeputadosResponse.Mandato> trajetoria(int id) {
        return service.trajetoria(id).stream().map(DeputadosMapper::mandato).toList();
    }

    @Override
    public List<DeputadosResponse.Semelhante> semelhantes(int id, Integer legislatura, int limite, boolean maisDiferentes) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return service.semelhantes(id, leg, limite, maisDiferentes).stream().map(DeputadosMapper::semelhante).toList();
    }

    @Override
    public DeputadosResponse.ComparacaoDeputados comparar(List<Integer> ids, Integer legislatura, Integer ano) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return DeputadosMapper.comparacao(service.comparar(ids.stream().distinct().toList(), leg, ano));
    }
}
