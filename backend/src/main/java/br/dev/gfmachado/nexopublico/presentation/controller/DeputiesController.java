package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.DeputiesService;
import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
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
    private final ReferencesService references;
    private final DeputySpendingMapper spendingMapper;

    public DeputiesController(DeputiesService service, ReferencesService references,
                               DeputySpendingMapper spendingMapper) {
        this.service = service;
        this.references = references;
        this.spendingMapper = spendingMapper;
    }

    @Override
    public PageResponse<DeputiesResponse.Listing> list(QueriesRequest.Deputies request) {
        return Conversions.pagina(service.list(DeputiesMapper.filter(request, references.legislaturaAtual())),
                DeputiesMapper::listing);
    }

    @Override
    public DeputiesResponse.Profile perfil(int id, Integer legislatura) {
        return DeputiesMapper.perfil(service.perfil(id, legislatura));
    }

    @Override
    public DeputySpendingResponse gastos(int id, DeputySpendingRequest request) {
        return spendingMapper.toResponse(service.gastos(spendingMapper.toDto(id, request)));
    }

    @Override
    public PageResponse<DeputiesResponse.Vote> votacoes(int id, QueriesRequest.DeputyVotes r) {
        return Conversions.pagina(service.votos(new DeputyQueries.VoteFilter(id, r.ano(),
                        Boolean.TRUE.equals(r.divergencias()), Pagination.pagina(r.pagina()), Pagination.itens(r.itens()))),
                DeputiesMapper::voto);
    }

    @Override
    public PageResponse<DeputiesResponse.Authorship> proposicoes(int id, QueriesRequest.DeputyProposals r) {
        return Conversions.pagina(service.authorships(new DeputyQueries.AuthorshipFilter(id, r.tipo(), r.proponente(),
                        Pagination.pagina(r.pagina()), Pagination.itens(r.itens()))),
                DeputiesMapper::authorship);
    }

    @Override
    public DeputiesResponse.Activity activity(int id, Integer legislatura) {
        int leg = legislatura != null ? legislatura : references.legislaturaAtual();
        return DeputiesMapper.activity(service.activity(id, leg), leg);
    }

    @Override
    public DeputiesResponse.Distribution distribution(Integer legislatura) {
        int leg = legislatura != null ? legislatura : references.legislaturaAtual();
        return DeputiesMapper.distribution(service.distribution(leg));
    }

    @Override
    public List<DeputiesResponse.Mandate> trajectory(int id) {
        return service.trajectory(id).stream().map(DeputiesMapper::mandate).toList();
    }

    @Override
    public List<DeputiesResponse.SimilarDeputy> similarItems(int id, Integer legislatura, int limite, boolean maisDiferentes) {
        int leg = legislatura != null ? legislatura : references.legislaturaAtual();
        return service.similarItems(id, leg, limite, maisDiferentes).stream().map(DeputiesMapper::similar).toList();
    }

    @Override
    public DeputiesResponse.DeputyComparison compare(List<Integer> ids, Integer legislatura, Integer ano) {
        int leg = legislatura != null ? legislatura : references.legislaturaAtual();
        return DeputiesMapper.comparacao(service.compare(ids.stream().distinct().toList(), leg, ano));
    }
}
