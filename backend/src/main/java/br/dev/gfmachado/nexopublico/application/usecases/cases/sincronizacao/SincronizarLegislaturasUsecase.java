package br.dev.gfmachado.nexopublico.application.usecases.cases.sincronizacao;

import br.dev.gfmachado.nexopublico.application.dto.ResultadoCargaDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.Legislatura;
import br.dev.gfmachado.nexopublico.core.port.CadastroBasicoPorta;
import br.dev.gfmachado.nexopublico.infrastructure.camara.client.LegislaturasClient;
import br.dev.gfmachado.nexopublico.infrastructure.camara.dto.LegislaturasRaw;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Todas as legislaturas (são ~57, sem carga_id: dado histórico que não muda).
 */
@Component
public class SincronizarLegislaturasUsecase implements Usecase<Void, ResultadoCargaDTO> {

    private static final int ITENS_POR_PAGINA = 100;

    private final LegislaturasClient client;
    private final CadastroBasicoPorta cadastros;

    public SincronizarLegislaturasUsecase(LegislaturasClient client, CadastroBasicoPorta cadastros) {
        this.client = client;
        this.cadastros = cadastros;
    }

    @Override
    public ResultadoCargaDTO executar(Void entrada) {
        Instant inicio = Instant.now();
        List<Legislatura> todas = new ArrayList<>();
        int pagina = 1;
        LegislaturasRaw.Listar.ServerResponseRaw resposta;
        do {
            resposta = client.listar(new LegislaturasRaw.Listar.ClientRequestRaw(
                    null, null, pagina++, ITENS_POR_PAGINA, null, null));
            resposta.dados().forEach(l -> todas.add(new Legislatura(l.id(), l.dataInicio(), l.dataFim())));
        } while (resposta.temProximaPagina());

        int gravadas = cadastros.salvarLegislaturas(todas);
        return new ResultadoCargaDTO(null, "legislaturas", null, ResultadoCargaDTO.Situacao.CONCLUIDA, todas.size(),
                gravadas, 0, Duration.between(inicio, Instant.now()), null);
    }
}
