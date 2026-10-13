package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.NovaCarga;
import br.dev.gfmachado.nexopublico.core.model.Partido;
import br.dev.gfmachado.nexopublico.core.port.CadastroBasicoPorta;
import br.dev.gfmachado.nexopublico.core.port.CargaPorta;
import br.dev.gfmachado.nexopublico.infrastructure.camara.client.PartidosClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.PartidosRaw;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Partidos das legislaturas informadas. Sem o filtro de legislatura a API devolve só os partidos com
 * deputados em exercício hoje, o que não basta para resolver siglas de anos anteriores.
 */
@Component
public class SincronizarPartidosUsecase implements Usecase<List<Integer>, ResultadoCargaDTO> {

    private static final int ITENS_POR_PAGINA = 100;

    private final PartidosClient client;
    private final CadastroBasicoPorta cadastros;
    private final CargaPorta cargas;

    public SincronizarPartidosUsecase(PartidosClient client, CadastroBasicoPorta cadastros, CargaPorta cargas) {
        this.client = client;
        this.cadastros = cadastros;
        this.cargas = cargas;
    }

    @Override
    public ResultadoCargaDTO executar(List<Integer> legislaturas) {
        Instant inicio = Instant.now();
        int cargaId = cargas.iniciar(new NovaCarga(
                NovaCarga.FonteCarga.API, "partidos", "/partidos?idLegislatura=" + legislaturas, 1,
                null, null, null, null));
        try {
            Map<Integer, Partido> porId = new LinkedHashMap<>();
            int pagina = 1;
            PartidosRaw.Listar.ServerResponseRaw resposta;
            do {
                resposta = client.listar(new PartidosRaw.Listar.ClientRequestRaw(
                        null, legislaturas, null, null, pagina++, ITENS_POR_PAGINA, null, null));
                resposta.dados().forEach(p ->
                        porId.put(p.id().intValue(), new Partido(p.id().intValue(), p.sigla(), p.nome())));
            } while (resposta.temProximaPagina());

            int gravadas = cadastros.salvarPartidos(List.copyOf(porId.values()), cargaId);
            cargas.concluir(cargaId, porId.size(), gravadas);
            return ResultadoCargaDTO.concluida(cargaId, "partidos", null, porId.size(), gravadas, 0,
                    Duration.between(inicio, Instant.now()));
        } catch (RuntimeException e) {
            cargas.falhar(cargaId, e.toString());
            throw e;
        }
    }
}
