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
 * Search uma proposição na API da Câmara (dados, autores, temas, tramitações) e grava, registrando a carga
 * como SOB_DEMANDA. Usado pela fila quando alguém abre uma proposição que não veio nas cargas em massa.
 *
 * @return id da carga em controle.carga.
 */
@Component
public class LoadProposalOnDemandUsecase implements Usecase<Integer, Integer> {

    private final LegislativeProposalsClient client;
    private final StandaloneProposalPort proposicoes;
    private final DataLoadPort cargas;

    public LoadProposalOnDemandUsecase(LegislativeProposalsClient client, StandaloneProposalPort proposicoes,
                                               DataLoadPort cargas) {
        this.client = client;
        this.proposicoes = proposicoes;
        this.cargas = cargas;
    }

    @Override
    public Integer executar(Integer id) {
        long idCamara = id;
        int cargaId = cargas.iniciar(new NewDataLoad(NewDataLoad.LoadSource.SOB_DEMANDA, "proposicao",
                "/proposicoes/" + id, LegislativeProposalApiMapper.VERSAO, null, null, null, null));
        try {
            var detalhe = client.buscarPorId(new ProposicoesRaw.BuscarPorId.ClientRequestRaw(idCamara)).dados();
            var autores = client.autores(new ProposicoesRaw.Autores.ClientRequestRaw(idCamara)).dados();
            var temas = client.temas(new ProposicoesRaw.Temas.ClientRequestRaw(idCamara)).dados();
            var tramitacoes = client.tramitacoes(new ProposicoesRaw.Tramitacoes.ClientRequestRaw(idCamara, null, null)).dados();

            CompleteProposal p = LegislativeProposalApiMapper.toModelo(detalhe, autores, temas, tramitacoes);
            proposicoes.gravar(p, cargaId);
            cargas.concluir(cargaId, 1 + autores.size() + temas.size() + tramitacoes.size(),
                    1 + p.autores().size() + p.temas().size() + p.tramitacoes().size());
            return cargaId;
        } catch (RuntimeException e) {
            cargas.falhar(cargaId, e.toString());
            throw e;
        }
    }
}
