package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.request.ConsultasRequest;
import br.dev.gfmachado.nexopublico.presentation.request.GastosDeputadoRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputadosResponse;
import br.dev.gfmachado.nexopublico.presentation.response.GastosDeputadoResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PaginaResponse;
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
 * Endpoints públicos de deputados. O {id} é o id do deputado na Câmara. Sem {@code legislatura}, vale a
 * atual (na lista) ou a última do deputado (no perfil).
 */
@Tag(name = "Deputados", description = "Perfil, gastos, votos, proposições e atuação. O id é o da Câmara.")
@RequestMapping("/api/deputados")
public interface DeputadosApi {

    @Operation(summary = "Lista de deputados",
            description = "Filtros por nome, partido, UF, sexo e exercício; ordenação por métrica; paginação.")
    @GetMapping
    PaginaResponse<DeputadosResponse.Listagem> listar(@Valid @ParameterObject ConsultasRequest.Deputados request);

    @Operation(summary = "Distribuição das métricas",
            description = "Valores de cada métrica entre os deputados da legislatura, em ordem crescente (a base das "
                    + "medianas da Câmara). Para mostrar um deputado entre todos.")
    @GetMapping("/distribuicao")
    DeputadosResponse.Distribuicao distribuicao(@RequestParam(required = false) @Min(1) @Max(99) Integer legislatura);

    @Operation(summary = "Perfil do deputado",
            description = "Métricas da legislatura e medianas da Câmara e do partido para comparação.")
    @GetMapping("/{id}")
    DeputadosResponse.Perfil perfil(@PathVariable int id, @RequestParam(required = false) @Min(1) @Max(99) Integer legislatura);

    @Operation(summary = "Gastos da cota parlamentar",
            description = "Totais por categoria, lançamentos (com \"acima do padrão\") e mediana da Câmara.")
    @GetMapping("/{id}/gastos")
    GastosDeputadoResponse gastos(@PathVariable int id, @Valid @ParameterObject GastosDeputadoRequest request);

    @Operation(summary = "Votos do deputado",
            description = "Votações nominais, com as orientações do partido e do Governo.")
    @GetMapping("/{id}/votacoes")
    PaginaResponse<DeputadosResponse.Voto> votacoes(@PathVariable int id,
                                                    @Valid @ParameterObject ConsultasRequest.VotosDeputado request);

    @Operation(summary = "Proposições de autoria do deputado")
    @GetMapping("/{id}/proposicoes")
    PaginaResponse<DeputadosResponse.Autoria> proposicoes(@PathVariable int id,
                                                          @Valid @ParameterObject ConsultasRequest.ProposicoesDeputado request);

    @Operation(summary = "Atuação na legislatura", description = "Órgãos (com cargo e período), frentes e relatorias.")
    @GetMapping("/{id}/atuacao")
    DeputadosResponse.Atuacao atuacao(@PathVariable int id, @RequestParam(required = false) @Min(1) @Max(99) Integer legislatura);

    @Operation(summary = "Trajetória", description = "Partido, UF e situação ao longo de todas as legislaturas.")
    @GetMapping("/{id}/trajetoria")
    List<DeputadosResponse.Mandato> trajetoria(@PathVariable int id);

    @Operation(summary = "Deputados que votam parecido",
            description = "Os que mais (ou menos, com maisDiferentes=true) votam igual no Plenário.")
    @GetMapping("/{id}/semelhantes")
    List<DeputadosResponse.Semelhante> semelhantes(@PathVariable int id,
                                                   @RequestParam(required = false) @Min(1) @Max(99) Integer legislatura,
                                                   @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limite,
                                                   @RequestParam(defaultValue = "false") boolean maisDiferentes);

    @Operation(summary = "Comparar deputados",
            description = "De 2 a 4 deputados: perfis lado a lado, concordância de voto entre eles e, com `ano`, os gastos por categoria de cada um.")
    @GetMapping("/comparar")
    DeputadosResponse.ComparacaoDeputados comparar(@RequestParam @Size(min = 2, max = 4) List<Integer> ids,
                                                   @RequestParam(required = false) @Min(1) @Max(99) Integer legislatura,
                                                   @RequestParam(required = false) @Min(2008) @Max(2100) Integer ano);
}
