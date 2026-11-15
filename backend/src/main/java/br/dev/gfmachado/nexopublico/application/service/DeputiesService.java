package br.dev.gfmachado.nexopublico.application.service;

import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingFilterDTO;
import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingResultDTO;
import br.dev.gfmachado.nexopublico.application.dto.consulta.DeputyComparisonDTO;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.FindDeputyActivityUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.FindDistributionUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.FindDeputySpendingUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.FindDeputyProfileUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.FindSimilarDeputiesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.FindDeputyTrajectoryUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.CompareDeputiesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.ListDeputiesUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.ListDeputyProposalsUsecase;
import br.dev.gfmachado.nexopublico.application.usecases.cases.deputados.ListDeputyVotesUsecase;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true, timeout = 10)
public class DeputiesService {

    private final ListDeputiesUsecase listar;
    private final FindDeputyProfileUsecase perfil;
    private final FindDeputySpendingUsecase gastos;
    private final ListDeputyVotesUsecase votos;
    private final ListDeputyProposalsUsecase autorias;
    private final FindDeputyActivityUsecase atuacao;
    private final FindDeputyTrajectoryUsecase trajetoria;
    private final FindDistributionUsecase distribuicao;
    private final FindSimilarDeputiesUsecase semelhantes;
    private final CompareDeputiesUsecase comparar;

    public DeputiesService(ListDeputiesUsecase listar, FindDeputyProfileUsecase perfil,
                            FindDeputySpendingUsecase gastos, ListDeputyVotesUsecase votos,
                            ListDeputyProposalsUsecase autorias, FindDeputyActivityUsecase atuacao,
                            FindDeputyTrajectoryUsecase trajetoria, FindDistributionUsecase distribuicao,
                            FindSimilarDeputiesUsecase semelhantes,
                            CompareDeputiesUsecase comparar) {
        this.listar = listar;
        this.perfil = perfil;
        this.gastos = gastos;
        this.votos = votos;
        this.autorias = autorias;
        this.atuacao = atuacao;
        this.trajetoria = trajetoria;
        this.distribuicao = distribuicao;
        this.semelhantes = semelhantes;
        this.comparar = comparar;
    }

    public Page<DeputyQueries.Listing> listar(DeputyQueries.Filter filtro) {
        return listar.executar(filtro);
    }

    public DeputyQueries.ComparedProfile perfil(int id, Integer legislatura) {
        return perfil.executar(new FindDeputyProfileUsecase.Input(id, legislatura));
    }

    public DeputySpendingResultDTO gastos(DeputySpendingFilterDTO filtro) {
        return gastos.executar(filtro);
    }

    public Page<DeputyQueries.Vote> votos(DeputyQueries.VoteFilter filtro) {
        return votos.executar(filtro);
    }

    public Page<DeputyQueries.Authorship> autorias(DeputyQueries.AuthorshipFilter filtro) {
        return autorias.executar(filtro);
    }

    public DeputyQueries.Activity atuacao(int id, int legislatura) {
        return atuacao.executar(new FindDeputyActivityUsecase.Input(id, legislatura));
    }

    /** Muda só nas cargas (SynchronizationService limpa os caches ao final de cada uma). */
    @Cacheable(value = "distribuicao-deputados", sync = true)
    public DeputyQueries.Distribution distribuicao(int legislatura) {
        return distribuicao.executar(legislatura);
    }

    public List<DeputyQueries.Mandate> trajetoria(int id) {
        List<DeputyQueries.Mandate> mandatos = trajetoria.executar(id);
        if (mandatos.isEmpty()) throw new ResourceNotFoundException("deputado", id);
        return mandatos;
    }

    public List<AnalysisQueries.Similarity> semelhantes(int id, int legislatura, int limite, boolean maisDiferentes) {
        return semelhantes.executar(new FindSimilarDeputiesUsecase.Input(id, legislatura, limite, maisDiferentes));
    }

    public DeputyComparisonDTO comparar(List<Integer> ids, int legislatura, Integer ano) {
        return comparar.executar(new CompareDeputiesUsecase.Input(ids, legislatura, ano));
    }
}
