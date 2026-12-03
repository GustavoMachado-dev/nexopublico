package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.mapping.LegislativeProposalApiMapper;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.model.CompleteProposal;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.core.port.StandaloneProposalPort;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.client.LegislativeProposalsClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.ProposicoesRaw;
import org.springframework.stereotype.Component;

/**
 * Fetches a legislative proposal from the Chamber API (data, authors, topics, processing steps)
 * and stores it, recording the data load as ON_DEMAND. Used by the queue when someone opens a
 * proposal that did not come in the bulk data loads.
 */
@Component
public class LoadProposalOnDemandUsecase implements Usecase<Integer, Integer> {

    private final LegislativeProposalsClient client;
    private final StandaloneProposalPort proposals;
    private final DataLoadPort loads;

    /** Receives the Chamber's legislative proposals API, the proposal store and the data loads. */
    public LoadProposalOnDemandUsecase(
        LegislativeProposalsClient client,
        StandaloneProposalPort proposals,
        DataLoadPort loads
    ) {
        this.client = client;
        this.proposals = proposals;
        this.loads = loads;
    }

    /**
     * Opens the data load, fetches and stores the proposal with the Chamber id and completes the
     * data load; a failure marks the data load as failed and is thrown again.
     *
     * @return id of the data load in {@code controle.carga}
     */
    @Override
    public Integer execute(Integer id) {
        long chamberId = id;

        int loadId = loads.start(
            new NewDataLoad(
                NewDataLoad.LoadSource.ON_DEMAND,
                "proposicao",
                "/proposicoes/" + id,
                LegislativeProposalApiMapper.VERSION,
                null,
                null,
                null,
                null
            )
        );

        try {
            var detail = client.findById(new ProposicoesRaw.BuscarPorId.ClientRequestRaw(chamberId)).dados();
            var authors = client.authors(new ProposicoesRaw.Autores.ClientRequestRaw(chamberId)).dados();
            var themes = client.themes(new ProposicoesRaw.Temas.ClientRequestRaw(chamberId)).dados();

            var proceedings = (client.proceedings(new ProposicoesRaw.Tramitacoes.ClientRequestRaw(chamberId, null, null))
                .dados()
            );

            CompleteProposal p = LegislativeProposalApiMapper.toModel(
                detail,
                authors,
                themes,
                proceedings
            );

            proposals.persist(p, loadId);

            loads.complete(
                loadId,
                1 + authors.size() + themes.size() + proceedings.size(),
                1 + p.authors().size() + p.themes().size() + p.proceedings().size()
            );

            return loadId;
        } catch (RuntimeException e) {
            loads.markFailed(loadId, e.toString());
            throw e;
        }
    }
}
