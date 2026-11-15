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
    private final FindDeputyProfileUsecase perfil;
    private final FindDeputySpendingUsecase gastos;
    private final ListDeputyVotesUsecase votos;
    private final ListDeputyProposalsUsecase authorships;
    private final FindDeputyActivityUsecase activity;
    private final FindDeputyTrajectoryUsecase trajectory;
    private final FindDistributionUsecase distribution;
    private final FindSimilarDeputiesUsecase similarItems;
    private final CompareDeputiesUsecase compare;

    public DeputiesService(ListDeputiesUsecase list, FindDeputyProfileUsecase perfil,
                            FindDeputySpendingUsecase gastos, ListDeputyVotesUsecase votos,
                            ListDeputyProposalsUsecase authorships, FindDeputyActivityUsecase activity,
                            FindDeputyTrajectoryUsecase trajectory, FindDistributionUsecase distribution,
                            FindSimilarDeputiesUsecase similarItems,
                            CompareDeputiesUsecase compare) {
        this.list = list;
        this.perfil = perfil;
        this.gastos = gastos;
        this.votos = votos;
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

    public DeputyQueries.ComparedProfile perfil(int id, Integer legislatura) {
        return perfil.execute(new FindDeputyProfileUsecase.Input(id, legislatura));
    }

    public DeputySpendingResultDTO gastos(DeputySpendingFilterDTO filter) {
        return gastos.execute(filter);
    }

    public Page<DeputyQueries.Vote> votos(DeputyQueries.VoteFilter filter) {
        return votos.execute(filter);
    }

    public Page<DeputyQueries.Authorship> authorships(DeputyQueries.AuthorshipFilter filter) {
        return authorships.execute(filter);
    }

    public DeputyQueries.Activity activity(int id, int legislatura) {
        return activity.execute(new FindDeputyActivityUsecase.Input(id, legislatura));
    }

    /** Muda só nas cargas (SynchronizationService limpa os caches ao final de cada uma). */
    @Cacheable(value = "distribuicao-deputados", sync = true)
    public DeputyQueries.Distribution distribution(int legislatura) {
        return distribution.execute(legislatura);
    }

    public List<DeputyQueries.Mandate> trajectory(int id) {
        List<DeputyQueries.Mandate> mandates = trajectory.execute(id);
        if (mandates.isEmpty()) throw new ResourceNotFoundException("deputado", id);
        return mandates;
    }

    public List<AnalysisQueries.Similarity> similarItems(int id, int legislatura, int limite, boolean maisDiferentes) {
        return similarItems.execute(new FindSimilarDeputiesUsecase.Input(id, legislatura, limite, maisDiferentes));
    }

    public DeputyComparisonDTO compare(List<Integer> ids, int legislatura, Integer ano) {
        return compare.execute(new CompareDeputiesUsecase.Input(ids, legislatura, ano));
    }
}
