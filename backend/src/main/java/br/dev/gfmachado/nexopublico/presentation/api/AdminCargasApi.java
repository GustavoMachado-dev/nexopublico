package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.response.ConsultasResponse;
import br.dev.gfmachado.nexopublico.presentation.response.ResultadoCargaResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Disparo manual das cargas. Protegido por autenticação (ver SegurancaConfig); nunca público.
 * As chamadas são síncronas: respondem quando a carga termina. 409 se já houver uma carga em andamento.
 * Ordem para um banco vazio: cadastros da legislatura, depois cada ano.
 */
@Tag(name = "Admin: cargas", description = "Cargas manuais (HTTP Basic). Síncronas; 409 se já houver uma em andamento.")
@SecurityRequirement(name = "admin")
@RequestMapping("/admin/cargas")
public interface AdminCargasApi {

    @Operation(summary = "Carregar cadastros",
            description = "Legislaturas, partidos, deputados e histórico, órgãos e composição, frentes e membros.")
    @PostMapping("/cadastros")
    List<ResultadoCargaResponse> cadastros(@RequestParam(defaultValue = "57") int legislatura,
                                           @RequestParam(defaultValue = "false") boolean forcar);

    @Operation(summary = "Carregar um ano", description = "Proposições, eventos, votações e despesas do ano, e os resumos.")
    @PostMapping("/anos/{ano}")
    List<ResultadoCargaResponse> ano(@PathVariable int ano, @RequestParam(defaultValue = "false") boolean forcar);

    @Operation(summary = "Carregar só as despesas da cota do ano")
    @PostMapping("/despesas/{ano}")
    ResultadoCargaResponse despesas(@PathVariable int ano);

    @Operation(summary = "Cargas recentes", description = "Registradas em controle.carga (sucesso, falha, linhas).")
    @GetMapping
    List<ConsultasResponse.Carga> recentes(@RequestParam(defaultValue = "50") @Min(1) @Max(500) int limite);

    @Operation(summary = "Recalcular resumos do ano", description = "Presença, fidelidade, alinhamento e produção.")
    @PostMapping("/resumos/{ano}")
    ResultadoCargaResponse resumos(@PathVariable int ano);
}
