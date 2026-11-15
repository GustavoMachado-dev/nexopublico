package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.LegislativeTerm;
import br.dev.gfmachado.nexopublico.core.port.ReferenceDataPort;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.client.LegislativeTermsClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.LegislaturasRaw;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Todas as legislaturas (são ~57, sem carga_id: dado histórico que não muda).
 */
@Component
public class SyncLegislativeTermsUsecase implements Usecase<Void, DataLoadResultDTO> {

    private static final int ITENS_POR_PAGINA = 100;

    private final LegislativeTermsClient client;
    private final ReferenceDataPort cadastros;

    public SyncLegislativeTermsUsecase(LegislativeTermsClient client, ReferenceDataPort cadastros) {
        this.client = client;
        this.cadastros = cadastros;
    }

    @Override
    public DataLoadResultDTO executar(Void entrada) {
        Instant inicio = Instant.now();
        List<LegislativeTerm> todas = new ArrayList<>();
        int pagina = 1;
        LegislaturasRaw.Listar.ServerResponseRaw resposta;
        do {
            resposta = client.listar(new LegislaturasRaw.Listar.ClientRequestRaw(
                    null, null, pagina++, ITENS_POR_PAGINA, null, null));
            resposta.dados().forEach(l -> todas.add(new LegislativeTerm(l.id(), l.dataInicio(), l.dataFim())));
        } while (resposta.temProximaPagina());

        int gravadas = cadastros.salvarLegislaturas(todas);
        return new DataLoadResultDTO(null, "legislaturas", null, DataLoadResultDTO.Situation.CONCLUIDA, todas.size(),
                gravadas, 0, Duration.between(inicio, Instant.now()), null);
    }
}
