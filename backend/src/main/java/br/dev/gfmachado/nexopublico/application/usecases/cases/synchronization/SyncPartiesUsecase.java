package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.model.Party;
import br.dev.gfmachado.nexopublico.core.port.ReferenceDataPort;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.client.PartiesClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.dto.PartidosRaw;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Parties of the given legislative terms. Without the legislative term filter, the API returns
 * only the parties with deputies currently in office, which is not enough to resolve acronyms
 * from previous years.
 */
@Component
public class SyncPartiesUsecase implements Usecase<List<Integer>, DataLoadResultDTO> {

    /** Parties requested per page of the API. */
    private static final int ITEMS_PER_PAGE = 100;

    private final PartiesClient client;
    private final ReferenceDataPort registrations;
    private final DataLoadPort loads;

    /** Receives the Chamber's parties API, the reference data store and the data loads. */
    public SyncPartiesUsecase(PartiesClient client, ReferenceDataPort registrations, DataLoadPort loads) {
        this.client = client;
        this.registrations = registrations;
        this.loads = loads;
    }

    /**
     * Reads every page of the API for the legislative terms and saves each party once; a failure
     * marks the data load as failed and is thrown again.
     */
    @Override
    public DataLoadResultDTO execute(List<Integer> terms) {
        Instant start = Instant.now();

        int loadId = loads.start(
            new NewDataLoad(
                NewDataLoad.LoadSource.API,
                "partidos",
                "/partidos?idLegislatura=" + terms,
                1,
                null,
                null,
                null,
                null
            )
        );

        try {
            Map<Integer, Party> byId = new LinkedHashMap<>();
            int page = 1;
            PartidosRaw.Listar.ServerResponseRaw reply;

            do {
                reply = client.list(
                    new PartidosRaw.Listar.ClientRequestRaw(
                        null,
                        terms,
                        null,
                        null,
                        page++,
                        ITEMS_PER_PAGE,
                        null,
                        null
                    )
                );

                reply.dados().forEach(
                    p -> byId.put(
                        p.id().intValue(),
                        new Party(
                            p.id().intValue(),
                            p.sigla(),
                            p.nome()
                        )
                    )
                );
            } while (reply.temProximaPagina());

            int writtenRows = registrations.saveParties(
                List.copyOf(byId.values()),
                loadId
            );

            loads.complete(
                loadId,
                byId.size(),
                writtenRows
            );

            return DataLoadResultDTO.completed(
                loadId,
                "partidos",
                null,
                byId.size(),
                writtenRows,
                0,
                Duration.between(start, Instant.now())
            );
        } catch (RuntimeException e) {
            loads.markFailed(loadId, e.toString());
            throw e;
        }
    }
}
