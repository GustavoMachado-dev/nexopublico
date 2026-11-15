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

    private static final int ITEMS_PER_PAGE = 100;

    private final LegislativeTermsClient client;
    private final ReferenceDataPort cadastros;

    public SyncLegislativeTermsUsecase(LegislativeTermsClient client, ReferenceDataPort cadastros) {
        this.client = client;
        this.cadastros = cadastros;
    }

    @Override
    public DataLoadResultDTO execute(Void entry) {
        Instant inicio = Instant.now();
        List<LegislativeTerm> todas = new ArrayList<>();
        int pagina = 1;
        LegislaturasRaw.Listar.ServerResponseRaw reply;
        do {
            reply = client.list(new LegislaturasRaw.Listar.ClientRequestRaw(
                    null, null, pagina++, ITEMS_PER_PAGE, null, null));
            reply.dados().forEach(l -> todas.add(new LegislativeTerm(l.id(), l.dataInicio(), l.dataFim())));
        } while (reply.temProximaPagina());

        int writtenRows = cadastros.saveTerms(todas);
        return new DataLoadResultDTO(null, "legislaturas", null, DataLoadResultDTO.Situation.CONCLUIDA, todas.size(),
                writtenRows, 0, Duration.between(inicio, Instant.now()), null);
    }
}
