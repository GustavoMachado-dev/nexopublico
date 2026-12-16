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

/** Implements {@link DeputiesApi}: converts each request into a DTO, calls the service and maps the result. */
@RestController
public class DeputiesController implements DeputiesApi {

    private final DeputiesService service;
    private final ReferencesService references;
    private final DeputySpendingMapper spendingMapper;

    public DeputiesController(
        DeputiesService service,
        ReferencesService references,
        DeputySpendingMapper spendingMapper)
    {
        this.service = service;
        this.references = references;
        this.spendingMapper = spendingMapper;
    }

    @Override
    public PageResponse<DeputiesResponse.Listing> list(QueriesRequest.Deputies request) {
        return Conversions.page(
            service.list(
                DeputiesMapper.filter(request, references.currentTerm())
            ),
            DeputiesMapper::listing
        );
    }

    @Override
    public DeputiesResponse.Profile profile(int id, Integer term) {
        return DeputiesMapper.profile(service.profile(id, term));
    }

    @Override
    public DeputySpendingResponse spending(int id, DeputySpendingRequest request) {
        return spendingMapper.toResponse(service.spending(spendingMapper.toDto(id, request)));
    }

    @Override
    public PageResponse<DeputiesResponse.Vote> votingEvents(int id, QueriesRequest.DeputyVotes r) {
        return Conversions.page(
            service.votes(
                new DeputyQueries.VoteFilter(id,
                    r.year(),
                    Boolean.TRUE.equals(r.divergences()),
                    Pagination.page(r.page()),
                    Pagination.items(r.items())
                )
            ),
            DeputiesMapper::vote
        );
    }

    @Override
    public PageResponse<DeputiesResponse.Authorship> proposals(int id, QueriesRequest.DeputyProposals r) {
        return Conversions.page(
            service.authorships(
                new DeputyQueries.AuthorshipFilter(
                    id,
                    r.kind(),
                    r.proponent(),
                    Pagination.page(r.page()),
                    Pagination.items(r.items())
                )
            ),
            DeputiesMapper::authorship
        );
    }

    @Override
    public DeputiesResponse.Activity activity(int id, Integer term) {
        int leg = term != null ? term : references.currentTerm();
        return DeputiesMapper.activity(service.activity(id, leg), leg);
    }

    @Override
    public DeputiesResponse.Distribution distribution(Integer term) {
        int leg = term != null ? term : references.currentTerm();
        return DeputiesMapper.distribution(service.distribution(leg));
    }

    @Override
    public List<DeputiesResponse.Mandate> trajectory(int id) {
        return service.trajectory(id).stream().map(DeputiesMapper::mandate).toList();
    }

    @Override
    public List<DeputiesResponse.SimilarDeputy> similarItems(int id, Integer term, int limit, boolean mostDifferent) {
        int leg = term != null ? term : references.currentTerm();
        return service.similarItems(id, leg, limit, mostDifferent).stream().map(DeputiesMapper::similar).toList();
    }

    @Override
    public DeputiesResponse.DeputyComparison compare(List<Integer> ids, Integer term, Integer year) {
        int leg = term != null ? term : references.currentTerm();
        return DeputiesMapper.comparison(service.compare(ids.stream().distinct().toList(), leg, year));
    }
}
