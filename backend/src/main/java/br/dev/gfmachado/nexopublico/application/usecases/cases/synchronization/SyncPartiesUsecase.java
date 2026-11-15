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
 * Parties das legislaturas informadas. Sem o filtro de legislatura a API devolve só os partidos com
 * deputados em exercício hoje, o que não basta para resolver siglas de anos anteriores.
 */
@Component
public class SyncPartiesUsecase implements Usecase<List<Integer>, DataLoadResultDTO> {

    private static final int ITEMS_PER_PAGE = 100;

    private final PartiesClient client;
    private final ReferenceDataPort cadastros;
    private final DataLoadPort cargas;

    public SyncPartiesUsecase(PartiesClient client, ReferenceDataPort cadastros, DataLoadPort cargas) {
        this.client = client;
        this.cadastros = cadastros;
        this.cargas = cargas;
    }

    @Override
    public DataLoadResultDTO execute(List<Integer> legislaturas) {
        Instant inicio = Instant.now();
        int cargaId = cargas.start(new NewDataLoad(
                NewDataLoad.LoadSource.API, "partidos", "/partidos?idLegislatura=" + legislaturas, 1,
                null, null, null, null));
        try {
            Map<Integer, Party> byId = new LinkedHashMap<>();
            int pagina = 1;
            PartidosRaw.Listar.ServerResponseRaw reply;
            do {
                reply = client.list(new PartidosRaw.Listar.ClientRequestRaw(
                        null, legislaturas, null, null, pagina++, ITEMS_PER_PAGE, null, null));
                reply.dados().forEach(p ->
                        byId.put(p.id().intValue(), new Party(p.id().intValue(), p.sigla(), p.nome())));
            } while (reply.temProximaPagina());

            int writtenRows = cadastros.saveParties(List.copyOf(byId.values()), cargaId);
            cargas.complete(cargaId, byId.size(), writtenRows);
            return DataLoadResultDTO.completed(cargaId, "partidos", null, byId.size(), writtenRows, 0,
                    Duration.between(inicio, Instant.now()));
        } catch (RuntimeException e) {
            cargas.markFailed(cargaId, e.toString());
            throw e;
        }
    }
}
