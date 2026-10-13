package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.request.ConsultasRequest;
import br.dev.gfmachado.nexopublico.presentation.request.GastosDeputadoRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputadosResponse;
import br.dev.gfmachado.nexopublico.presentation.response.GastosDeputadoResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PaginaResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Endpoints públicos de deputados. O {id} é o id do deputado na Câmara. Sem {@code legislatura}, vale a
 * atual (na lista) ou a última do deputado (no perfil).
 */
@RequestMapping("/api/deputados")
public interface DeputadosApi {

    /** Lista com filtros (nome, partido, UF, sexo, em exercício), ordenação por métrica e paginação. */
    @GetMapping
    PaginaResponse<DeputadosResponse.Listagem> listar(@Valid ConsultasRequest.Deputados request);

    /** Perfil com métricas da legislatura e medianas da Câmara e do partido para comparação. */
    @GetMapping("/{id}")
    DeputadosResponse.Perfil perfil(@PathVariable int id, @RequestParam(required = false) @Min(1) Integer legislatura);

    /** Gastos da cota: totais por categoria, lançamentos (com "acima do padrão") e mediana da Câmara. */
    @GetMapping("/{id}/gastos")
    GastosDeputadoResponse gastos(@PathVariable int id, @Valid GastosDeputadoRequest request);

    /** Votos nas votações nominais, com as orientações do partido e do Governo. */
    @GetMapping("/{id}/votacoes")
    PaginaResponse<DeputadosResponse.Voto> votacoes(@PathVariable int id, @Valid ConsultasRequest.VotosDeputado request);

    /** Proposições de autoria do deputado. */
    @GetMapping("/{id}/proposicoes")
    PaginaResponse<DeputadosResponse.Autoria> proposicoes(@PathVariable int id,
                                                          @Valid ConsultasRequest.ProposicoesDeputado request);

    /** Órgãos (com cargo e período), frentes e relatorias na legislatura. */
    @GetMapping("/{id}/atuacao")
    DeputadosResponse.Atuacao atuacao(@PathVariable int id, @RequestParam(required = false) @Min(1) Integer legislatura);

    /** Partido, UF e situação ao longo de todas as legislaturas. */
    @GetMapping("/{id}/trajetoria")
    List<DeputadosResponse.Mandato> trajetoria(@PathVariable int id);

    /** Deputados que mais (ou menos) votam igual no Plenário. */
    @GetMapping("/{id}/semelhantes")
    List<DeputadosResponse.Semelhante> semelhantes(@PathVariable int id,
                                                   @RequestParam(required = false) @Min(1) Integer legislatura,
                                                   @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limite,
                                                   @RequestParam(defaultValue = "false") boolean maisDiferentes);

    /** Compara de 2 a 4 deputados: perfis lado a lado e concordância de voto entre eles. */
    @GetMapping("/comparar")
    DeputadosResponse.ComparacaoDeputados comparar(@RequestParam @Size(min = 2, max = 4) List<Integer> ids,
                                                   @RequestParam(required = false) @Min(1) Integer legislatura);
}
