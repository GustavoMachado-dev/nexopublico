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

    public DeputiesService(ListDeputiesUsecase list, FindDeputyProfileUsecase profile,
                            FindDeputySpendingUsecase spending, ListDeputyVotesUsecase votes,
                            ListDeputyProposalsUsecase authorships, FindDeputyActivityUsecase activity,
                            FindDeputyTrajectoryUsecase trajectory, FindDistributionUsecase distribution,
                            FindSimilarDeputiesUsecase similarItems,
                            CompareDeputiesUsecase compare) {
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

    public Page<DeputyQueries.Listing> list(DeputyQueries.Filter filter) {
        return list.execute(filter);
    }

    public DeputyQueries.ComparedProfile profile(int id, Integer term) {
        return profile.execute(new FindDeputyProfileUsecase.Input(id, term));
    }

    public DeputySpendingResultDTO spending(DeputySpendingFilterDTO filter) {
        return spending.execute(filter);
    }

    public Page<DeputyQueries.Vote> votes(DeputyQueries.VoteFilter filter) {
        return votes.execute(filter);
    }

    public Page<DeputyQueries.Authorship> authorships(DeputyQueries.AuthorshipFilter filter) {
        return authorships.execute(filter);
    }

    public DeputyQueries.Activity activity(int id, int term) {
        return activity.execute(new FindDeputyActivityUsecase.Input(id, term));
    }

    /** Changes only with data loads (SynchronizationService clears the caches at the end of each one). */
    @Cacheable(value = "distribuicao-deputados", sync = true)
    public DeputyQueries.Distribution distribution(int term) {
        return distribution.execute(term);
    }

    public List<DeputyQueries.Mandate> trajectory(int id) {
        List<DeputyQueries.Mandate> mandates = trajectory.execute(id);
        if (mandates.isEmpty()) throw new ResourceNotFoundException("deputado", id);
        return mandates;
    }

    public List<AnalysisQueries.Similarity> similarItems(int id, int term, int limit, boolean mostDifferent) {
        return similarItems.execute(new FindSimilarDeputiesUsecase.Input(id, term, limit, mostDifferent));
    }

    public DeputyComparisonDTO compare(List<Integer> ids, int term, Integer year) {
        return compare.execute(new CompareDeputiesUsecase.Input(ids, term, year));
    }
}
