package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.DeputiesService;
import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.presentation.api.DeputiesApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.Conversions;
import br.dev.gfmachado.nexopublico.presentation.mapping.DeputiesMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.DeputySpendingMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Pagination;
import br.dev.gfmachado.nexopublico.presentation.request.QueriesRequest;
import br.dev.gfmachado.nexopublico.presentation.request.DeputySpendingRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputiesResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DeputySpendingResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class DeputiesController implements DeputiesApi {

    private final DeputiesService service;
    private final ReferencesService referencias;
    private final DeputySpendingMapper gastosMapper;

    public DeputiesController(DeputiesService service, ReferencesService referencias,
                               DeputySpendingMapper gastosMapper) {
        this.service = service;
        this.referencias = referencias;
        this.gastosMapper = gastosMapper;
    }

    @Override
    public PageResponse<DeputiesResponse.Listing> listar(QueriesRequest.Deputies request) {
        return Conversions.pagina(service.listar(DeputiesMapper.filtro(request, referencias.legislaturaAtual())),
                DeputiesMapper::listagem);
    }

    @Override
    public DeputiesResponse.Profile perfil(int id, Integer legislatura) {
        return DeputiesMapper.perfil(service.perfil(id, legislatura));
    }

    @Override
    public DeputySpendingResponse gastos(int id, DeputySpendingRequest request) {
        return gastosMapper.toResponse(service.gastos(gastosMapper.toDto(id, request)));
    }

    @Override
    public PageResponse<DeputiesResponse.Vote> votacoes(int id, QueriesRequest.DeputyVotes r) {
        return Conversions.pagina(service.votos(new DeputyQueries.VoteFilter(id, r.ano(),
                        Boolean.TRUE.equals(r.divergencias()), Pagination.pagina(r.pagina()), Pagination.itens(r.itens()))),
                DeputiesMapper::voto);
    }

    @Override
    public PageResponse<DeputiesResponse.Authorship> proposicoes(int id, QueriesRequest.DeputyProposals r) {
        return Conversions.pagina(service.autorias(new DeputyQueries.AuthorshipFilter(id, r.tipo(), r.proponente(),
                        Pagination.pagina(r.pagina()), Pagination.itens(r.itens()))),
                DeputiesMapper::autoria);
    }

    @Override
    public DeputiesResponse.Activity atuacao(int id, Integer legislatura) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return DeputiesMapper.atuacao(service.atuacao(id, leg), leg);
    }

    @Override
    public DeputiesResponse.Distribution distribuicao(Integer legislatura) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return DeputiesMapper.distribuicao(service.distribuicao(leg));
    }

    @Override
    public List<DeputiesResponse.Mandate> trajetoria(int id) {
        return service.trajetoria(id).stream().map(DeputiesMapper::mandato).toList();
    }

    @Override
    public List<DeputiesResponse.SimilarDeputy> semelhantes(int id, Integer legislatura, int limite, boolean maisDiferentes) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return service.semelhantes(id, leg, limite, maisDiferentes).stream().map(DeputiesMapper::semelhante).toList();
    }

    @Override
    public DeputiesResponse.DeputyComparison comparar(List<Integer> ids, Integer legislatura, Integer ano) {
        int leg = legislatura != null ? legislatura : referencias.legislaturaAtual();
        return DeputiesMapper.comparacao(service.comparar(ids.stream().distinct().toList(), leg, ano));
    }
}
