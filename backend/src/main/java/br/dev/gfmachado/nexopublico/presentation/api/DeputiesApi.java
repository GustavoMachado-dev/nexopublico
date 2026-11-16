package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.request.QueriesRequest;
import br.dev.gfmachado.nexopublico.presentation.request.DeputySpendingRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputiesResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DeputySpendingResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Public deputy endpoints. The {id} is the deputy's id in the Chamber. Without {@code legislatura}, the current
 * legislative term applies (in the list) or the deputy's latest one (in the profile).
 */
@Tag(name = "Deputados", description = "Perfil, gastos, votos, proposições e atuação. O id é o da Câmara.")
@RequestMapping("/api/deputados")
public interface DeputiesApi {

    @Operation(summary = "Lista de deputados",
            description = "Filtros por nome, partido, UF, sexo e exercício; ordenação por métrica; paginação.")
    @GetMapping
    PageResponse<DeputiesResponse.Listing> list(@Valid @ParameterObject QueriesRequest.Deputies request);

    @Operation(summary = "Distribuição das métricas",
            description = "Valores de cada métrica entre os deputados da legislatura, em ordem crescente (a base das "
                    + "medianas da Câmara). Para mostrar um deputado entre todos.")
    @GetMapping("/distribuicao")
    DeputiesResponse.Distribution distribution(@RequestParam(name = "legislatura", required = false) @Min(1) @Max(99) Integer term);

    @Operation(summary = "Perfil do deputado",
            description = "Métricas da legislatura e medianas da Câmara e do partido para comparação.")
    @GetMapping("/{id}")
    DeputiesResponse.Profile profile(@PathVariable int id, @RequestParam(name = "legislatura", required = false) @Min(1) @Max(99) Integer term);

    @Operation(summary = "Gastos da cota parlamentar",
            description = "Totais por categoria, lançamentos (com \"acima do padrão\") e mediana da Câmara.")
    @GetMapping("/{id}/gastos")
    DeputySpendingResponse spending(@PathVariable int id, @Valid @ParameterObject DeputySpendingRequest request);

    @Operation(summary = "Votos do deputado",
            description = "Votações nominais, com as orientações do partido e do Governo.")
    @GetMapping("/{id}/votacoes")
    PageResponse<DeputiesResponse.Vote> votingEvents(@PathVariable int id,
                                                    @Valid @ParameterObject QueriesRequest.DeputyVotes request);

    @Operation(summary = "Proposições de autoria do deputado")
    @GetMapping("/{id}/proposicoes")
    PageResponse<DeputiesResponse.Authorship> proposals(@PathVariable int id,
                                                          @Valid @ParameterObject QueriesRequest.DeputyProposals request);

    @Operation(summary = "Atuação na legislatura", description = "Órgãos (com cargo e período), frentes e relatorias.")
    @GetMapping("/{id}/atuacao")
    DeputiesResponse.Activity activity(@PathVariable int id, @RequestParam(name = "legislatura", required = false) @Min(1) @Max(99) Integer term);

    @Operation(summary = "Trajetória", description = "Partido, UF e situação ao longo de todas as legislaturas.")
    @GetMapping("/{id}/trajetoria")
    List<DeputiesResponse.Mandate> trajectory(@PathVariable int id);

    @Operation(summary = "Deputados que votam parecido",
            description = "Os que mais (ou menos, com maisDiferentes=true) votam igual no Plenário.")
    @GetMapping("/{id}/semelhantes")
    List<DeputiesResponse.SimilarDeputy> similarItems(@PathVariable int id,
                                                   @RequestParam(name = "legislatura", required = false) @Min(1) @Max(99) Integer term,
                                                   @RequestParam(name = "limite", defaultValue = "10") @Min(1) @Max(50) int limit,
                                                   @RequestParam(name = "maisDiferentes", defaultValue = "false") boolean mostDifferent);

    @Operation(summary = "Comparar deputados",
            description = "De 2 a 4 deputados: perfis lado a lado, concordância de voto entre eles e, com `ano`, os gastos por categoria de cada um.")
    @GetMapping("/comparar")
    DeputiesResponse.DeputyComparison compare(@RequestParam @Size(min = 2, max = 4) List<Integer> ids,
                                                   @RequestParam(name = "legislatura", required = false) @Min(1) @Max(99) Integer term,
                                                   @RequestParam(name = "ano", required = false) @Min(2008) @Max(2100) Integer year);
}
