package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.response.QueriesResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DataResponse;
import br.dev.gfmachado.nexopublico.presentation.response.QueueStateResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DataLoadResultResponse;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Disparo manual das cargas. Protegido por autenticação (ver SecurityConfig); nunca público.
 * As chamadas são síncronas: respondem quando a carga termina. 409 se já houver uma carga em andamento.
 * SortOrder para um banco vazio: cadastros da legislatura, depois cada ano.
 *
 * Fora da documentação OpenAPI pública, que descreve só o que um visitante pode usar. As rotas e os parâmetros
 * estão nesta interface e em implantacao/README.md.
 */
@Hidden
@RequestMapping("/admin/cargas")
public interface AdminDataLoadsApi {

    @Operation(summary = "Carregar cadastros",
            description = "Legislaturas, partidos, deputados e histórico, órgãos e composição, frentes e membros.")
    @PostMapping("/cadastros")
    List<DataLoadResultResponse> registrations(@RequestParam(name = "legislatura", defaultValue = "57") int term,
                                           @RequestParam(name = "forcar", defaultValue = "false") boolean force);

    @Operation(summary = "Carregar um ano", description = "Proposições, eventos, votações e despesas do ano, e os resumos.")
    @PostMapping("/anos/{ano}")
    List<DataLoadResultResponse> year(@PathVariable("ano") int year, @RequestParam(name = "forcar", defaultValue = "false") boolean force);

    @Operation(summary = "Carregar só as despesas da cota do ano")
    @PostMapping("/despesas/{ano}")
    DataLoadResultResponse expenses(@PathVariable("ano") int year);

    @Operation(summary = "Cargas recentes", description = "Registradas em controle.carga (sucesso, falha, linhas).")
    @GetMapping
    List<QueriesResponse.DataLoad> recent(@RequestParam(name = "limite", defaultValue = "50") @Min(1) @Max(500) int limit);

    // Fila do painel: enfileira cargas que rodam uma de cada vez, em segundo plano. Cada tarefa acompanha as suas
    // etapas (recursos da Câmara) ao vivo. 202 ao enfileirar; a foto da fila vem no corpo e em GET /admin/cargas/fila.

    @Operation(summary = "Enfileirar uma carga",
            description = "tipo: cadastros | ano | despesas | resumos. valor: legislatura (cadastros) ou ano (demais).")
    @PostMapping("/fila")
    ResponseEntity<QueueStateResponse> enqueue(@RequestParam("tipo") String kind,
                                                  @RequestParam("valor") int value,
                                                  @RequestParam(name = "forcar", defaultValue = "false") boolean force);

    @Operation(summary = "Estado da fila", description = "Em execução (com etapas ao vivo), pendentes e terminadas.")
    @GetMapping("/fila")
    QueueStateResponse queue();

    @Operation(summary = "Cancelar uma tarefa pendente da fila")
    @DeleteMapping("/fila/{id}")
    QueueStateResponse cancel(@PathVariable long id);

    @Operation(summary = "Limpar o histórico de tarefas terminadas da fila")
    @PostMapping("/fila/limpar-historico")
    QueueStateResponse clearHistory();

    @Operation(summary = "Recalcular resumos do ano", description = "Presença, fidelidade, alinhamento e produção.")
    @PostMapping("/resumos/{ano}")
    DataLoadResultResponse summaries(@PathVariable("ano") int year);

    @Operation(summary = "Gerar a base para download do ano",
            description = "Regenera os arquivos de todos os conjuntos do ano, sem carregar dados. As cargas já fazem isso.")
    @PostMapping("/exportacoes/{ano}")
    List<DataResponse.DataFile> exports(@PathVariable("ano") int year);
}
