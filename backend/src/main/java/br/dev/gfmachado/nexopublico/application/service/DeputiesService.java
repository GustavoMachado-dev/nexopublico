package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingFilterDTO;
import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingResultDTO;
import br.dev.gfmachado.nexopublico.application.dto.query.DeputyComparisonDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.FindDeputyActivityUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.FindDistributionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.FindDeputySpendingUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.FindDeputyProfileUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.FindSimilarDeputiesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.FindDeputyTrajectoryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.CompareDeputiesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.ListDeputiesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.ListDeputyProposalsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputies.ListDeputyVotesUsecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Facade of the deputies feature: list, profile and a deputy's spending, votes, authorships and
 * activity. Read-only transactions with a 10 s timeout.
 */
@Service
@Transactional(readOnly = true, timeout = 10)
public class DeputiesService {

    private final ListDeputiesUsecase list;
    private final FindDeputyProfileUsecase profile;
    private final FindDeputySpendingUsecase spending;
    private final ListDeputyVotesUsecase votes;
    private final ListDeputyProposalsUsecase authorships;
    private final FindDeputyActivityUsecase activity;
    private final FindDeputyTrajectoryUsecase trajectory;
    private final FindDistributionUsecase distribution;
    private final FindSimilarDeputiesUsecase similarItems;
    private final CompareDeputiesUsecase compare;

    /** Receives the deputies use cases. */
    public DeputiesService(
        ListDeputiesUsecase list,
        FindDeputyProfileUsecase profile,
        FindDeputySpendingUsecase spending,
        ListDeputyVotesUsecase votes,
        ListDeputyProposalsUsecase authorships,
        FindDeputyActivityUsecase activity,
        FindDeputyTrajectoryUsecase trajectory,
        FindDistributionUsecase distribution,
        FindSimilarDeputiesUsecase similarItems,
        CompareDeputiesUsecase compare
    ) {
        this.list = list;
        this.profile = profile;
        this.spending = spending;
        this.votes = votes;
        this.authorships = authorships;
        this.activity = activity;
        this.trajectory = trajectory;
        this.distribution = distribution;
        this.similarItems = similarItems;
        this.compare = compare;
    }

    /** One page of deputies matching the filter; cached when there is no name search (free text). */
    @Cacheable(
        value = "deputados-lista",
        condition = "#filter.name() == null || #filter.name().isBlank()"
    )
    public Page<DeputyQueries.Listing> list(DeputyQueries.Filter filter) {
        return list.execute(filter);
    }

    /** Profile of a deputy; a null term means the deputy's latest one. Cached until the next data load. */
    @Cacheable("deputado-perfil")
    public DeputyQueries.ComparedProfile profile(int id, Integer term) {
        return profile.execute(new FindDeputyProfileUsecase.Input(id, term));
    }

    /** Spending of a deputy for the filter, cached until the next data load. */
    @Cacheable(
        value = "deputado-gastos",
        unless = "#result == null"
    )
    public DeputySpendingResultDTO spending(DeputySpendingFilterDTO filter) {
        return spending.execute(filter);
    }

    /** One page of a deputy's votes matching the filter, cached until the next data load. */
    @Cacheable("deputado-votos")
    public Page<DeputyQueries.Vote> votes(DeputyQueries.VoteFilter filter) {
        return votes.execute(filter);
    }

    /**
     * One page of a deputy's authorships matching the filter, cached until the next data load or until the
     * on-demand queue writes proposals.
     */
    @Cacheable("deputado-autorias")
    public Page<DeputyQueries.Authorship> authorships(DeputyQueries.AuthorshipFilter filter) {
        return authorships.execute(filter);
    }

    /** Activity of a deputy in the legislative term, cached until the next data load. */
    @Cacheable("deputado-atuacao")
    public DeputyQueries.Activity activity(int id, int term) {
        return activity.execute(new FindDeputyActivityUsecase.Input(id, term));
    }

    /** Changes only with data loads (SynchronizationService clears the caches at the end of each one). */
    @Cacheable(value = "distribuicao-deputados", sync = true)
    public DeputyQueries.Distribution distribution(int term) {
        return distribution.execute(term);
    }

    /**
     * Mandates of a deputy, cached until the next data load.
     *
     * @throws ResourceNotFoundException (404) when the deputy has no mandate
     */
    @Cacheable("deputado-trajetoria")
    public List<DeputyQueries.Mandate> trajectory(int id) {
        List<DeputyQueries.Mandate> mandates = trajectory.execute(id);

        if (mandates.isEmpty()) {
            throw new ResourceNotFoundException("deputado", id);
        }

        return mandates;
    }

    /** Deputies who vote most alike, or most differently, in the legislative term. */
    public List<AnalysisQueries.Similarity> similarItems(int id, int term, int limit, boolean mostDifferent) {
        return similarItems.execute(
            new FindSimilarDeputiesUsecase.Input(
                id,
                term,
                limit,
                mostDifferent
            )
        );
    }

    /** Side-by-side comparison of deputies in the legislative term and, optionally, the year. */
    public DeputyComparisonDTO compare(List<Integer> ids, int term, Integer year) {
        return compare.execute(new CompareDeputiesUsecase.Input(ids, term, year));
    }
}
