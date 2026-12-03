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
 * All legislative terms (there are ~57, with no {@code carga_id}: historical data that does not
 * change).
 */
@Component
public class SyncLegislativeTermsUsecase implements Usecase<Void, DataLoadResultDTO> {

    /** Legislative terms requested per page of the API. */
    private static final int ITEMS_PER_PAGE = 100;

    private final LegislativeTermsClient client;
    private final ReferenceDataPort registrations;

    /** Receives the Chamber's legislative terms API and the reference data store. */
    public SyncLegislativeTermsUsecase(LegislativeTermsClient client, ReferenceDataPort registrations) {
        this.client = client;
        this.registrations = registrations;
    }

    /** Reads every page of the API and saves all the legislative terms at once. */
    @Override
    public DataLoadResultDTO execute(Void entry) {
        Instant start = Instant.now();
        List<LegislativeTerm> everyOne = new ArrayList<>();
        int page = 1;
        LegislaturasRaw.Listar.ServerResponseRaw reply;

        do {
            reply = client.list(
                new LegislaturasRaw.Listar.ClientRequestRaw(
                    null,
                    null,
                    page++,
                    ITEMS_PER_PAGE,
                    null,
                    null
                )
            );

            reply.dados().forEach(
                l -> everyOne.add(
                    new LegislativeTerm(
                        l.id(),
                        l.dataInicio(),
                        l.dataFim()
                    )
                )
            );
        } while (reply.temProximaPagina());

        int writtenRows = registrations.saveTerms(everyOne);

        return new DataLoadResultDTO(
            null,
            "legislaturas",
            null,
            DataLoadResultDTO.Situation.COMPLETED,
            everyOne.size(),
            writtenRows,
            0,
            Duration.between(start, Instant.now()),
            null
        );
    }
}
