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

    private static final int ITENS_POR_PAGINA = 100;

    private final PartiesClient client;
    private final ReferenceDataPort cadastros;
    private final DataLoadPort cargas;

    public SyncPartiesUsecase(PartiesClient client, ReferenceDataPort cadastros, DataLoadPort cargas) {
        this.client = client;
        this.cadastros = cadastros;
        this.cargas = cargas;
    }

    @Override
    public DataLoadResultDTO executar(List<Integer> legislaturas) {
        Instant inicio = Instant.now();
        int cargaId = cargas.iniciar(new NewDataLoad(
                NewDataLoad.LoadSource.API, "partidos", "/partidos?idLegislatura=" + legislaturas, 1,
                null, null, null, null));
        try {
            Map<Integer, Party> porId = new LinkedHashMap<>();
            int pagina = 1;
            PartidosRaw.Listar.ServerResponseRaw resposta;
            do {
                resposta = client.listar(new PartidosRaw.Listar.ClientRequestRaw(
                        null, legislaturas, null, null, pagina++, ITENS_POR_PAGINA, null, null));
                resposta.dados().forEach(p ->
                        porId.put(p.id().intValue(), new Party(p.id().intValue(), p.sigla(), p.nome())));
            } while (resposta.temProximaPagina());

            int gravadas = cadastros.salvarPartidos(List.copyOf(porId.values()), cargaId);
            cargas.concluir(cargaId, porId.size(), gravadas);
            return DataLoadResultDTO.concluida(cargaId, "partidos", null, porId.size(), gravadas, 0,
                    Duration.between(inicio, Instant.now()));
        } catch (RuntimeException e) {
            cargas.falhar(cargaId, e.toString());
            throw e;
        }
    }
}
