package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.mapping.ProposicaoApiMapper;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.NovaCarga;
import br.dev.gfmachado.nexopublico.core.model.ProposicaoCompleta;
import br.dev.gfmachado.nexopublico.core.port.CargaPorta;
import br.dev.gfmachado.nexopublico.core.port.ProposicaoAvulsaPorta;
import br.dev.gfmachado.nexopublico.infrastructure.camara.client.ProposicoesClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.ProposicoesRaw;
import org.springframework.stereotype.Component;

/**
 * Busca uma proposição na API da Câmara (dados, autores, temas, tramitações) e grava, registrando a carga
 * como SOB_DEMANDA. Usado pela fila quando alguém abre uma proposição que não veio nas cargas em massa.
 *
 * @return id da carga em controle.carga.
 */
@Component
public class CarregarProposicaoSobDemandaUsecase implements Usecase<Integer, Integer> {

    private final ProposicoesClient client;
    private final ProposicaoAvulsaPorta proposicoes;
    private final CargaPorta cargas;

    public CarregarProposicaoSobDemandaUsecase(ProposicoesClient client, ProposicaoAvulsaPorta proposicoes,
                                               CargaPorta cargas) {
        this.client = client;
        this.proposicoes = proposicoes;
        this.cargas = cargas;
    }

    @Override
    public Integer executar(Integer id) {
        long idCamara = id;
        int cargaId = cargas.iniciar(new NovaCarga(NovaCarga.FonteCarga.SOB_DEMANDA, "proposicao",
                "/proposicoes/" + id, ProposicaoApiMapper.VERSAO, null, null, null, null));
        try {
            var detalhe = client.buscarPorId(new ProposicoesRaw.BuscarPorId.ClientRequestRaw(idCamara)).dados();
            var autores = client.autores(new ProposicoesRaw.Autores.ClientRequestRaw(idCamara)).dados();
            var temas = client.temas(new ProposicoesRaw.Temas.ClientRequestRaw(idCamara)).dados();
            var tramitacoes = client.tramitacoes(new ProposicoesRaw.Tramitacoes.ClientRequestRaw(idCamara, null, null)).dados();

            ProposicaoCompleta p = ProposicaoApiMapper.toModelo(detalhe, autores, temas, tramitacoes);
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
