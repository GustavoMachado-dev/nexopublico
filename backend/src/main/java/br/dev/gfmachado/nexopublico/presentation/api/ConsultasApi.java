package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.presentation.request.ConsultasRequest;
import br.dev.gfmachado.nexopublico.presentation.response.ConsultasResponse;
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

/** Interfaces das consultas públicas além de deputados. Uma interface por funcionalidade. */
public final class ConsultasApi {

    private ConsultasApi() {}

    @RequestMapping("/api")
    public interface Gastos {

        /** Panorama da cota parlamentar no ano (ou mês): totais, série, categorias, rankings. */
        @GetMapping("/gastos")
        ConsultasResponse.PanoramaGastos panorama(@Valid ConsultasRequest.Gastos request);

        /** Fornecedores que mais receberam no ano, com busca por nome ou CNPJ/CPF. */
        @GetMapping("/fornecedores")
        PaginaResponse<ConsultasResponse.Fornecedor> fornecedores(@Valid ConsultasRequest.Fornecedores request);

        /** Detalhe de um fornecedor (id interno): deputados que pagaram, série mensal e categorias. */
        @GetMapping("/fornecedores/{id}")
        ConsultasResponse.FornecedorDetalhe fornecedor(@PathVariable int id,
                                                       @RequestParam(required = false) @Min(2008) @Max(2100) Integer ano);
    }

    @RequestMapping("/api/votacoes")
    public interface Votacoes {

        @GetMapping
        PaginaResponse<ConsultasResponse.Votacao> listar(@Valid ConsultasRequest.Votacoes request);

        /** Detalhe com placar por partido, coesão, orientações, votos e dissidentes. Id ex.: 2313792-92. */
        @GetMapping("/{id}")
        ConsultasResponse.VotacaoDetalhe detalhe(@PathVariable @Size(max = 30) String id);
    }

    @RequestMapping("/api/proposicoes")
    public interface Proposicoes {

        @GetMapping
        PaginaResponse<ConsultasResponse.Proposicao> listar(@Valid ConsultasRequest.Proposicoes request);

        @GetMapping("/{id}")
        ConsultasResponse.ProposicaoDetalhe detalhe(@PathVariable int id);
    }

    @RequestMapping("/api/partidos")
    public interface Partidos {

        @GetMapping
        List<ConsultasResponse.Partido> listar(@RequestParam(required = false) @Min(1) Integer legislatura);

        @GetMapping("/{id}")
        ConsultasResponse.PartidoDetalhe detalhe(@PathVariable int id,
                                                 @RequestParam(required = false) @Min(1) Integer legislatura);
    }

    @RequestMapping("/api")
    public interface Orgaos {

        @GetMapping("/orgaos")
        PaginaResponse<ConsultasResponse.Orgao> listar(@Valid ConsultasRequest.Orgaos request);

        @GetMapping("/orgaos/{id}")
        ConsultasResponse.OrgaoDetalhe detalhe(@PathVariable int id,
                                               @RequestParam(required = false) @Min(2000) @Max(2100) Integer ano);

        /** Agenda: reuniões, sessões e audiências no período (padrão: próximos 7 dias). */
        @GetMapping("/eventos")
        PaginaResponse<ConsultasResponse.Evento> eventos(@Valid ConsultasRequest.Eventos request);
    }

    @RequestMapping("/api/frentes")
    public interface Frentes {

        @GetMapping
        PaginaResponse<ConsultasResponse.Frente> listar(@Valid ConsultasRequest.Frentes request);

        @GetMapping("/{id}")
        ConsultasResponse.FrenteDetalhe detalhe(@PathVariable int id);
    }

    @RequestMapping("/api/analises")
    public interface Analises {

        /** Mapa 2D de proximidade de voto (escalonamento multidimensional sobre a concordância). */
        @GetMapping("/proximidade")
        ConsultasResponse.MapaProximidade proximidade(@RequestParam(required = false) @Min(1) Integer legislatura);

        /** Pares de frentes com mais membros em comum (índice de Jaccard). */
        @GetMapping("/frentes")
        List<ConsultasResponse.Sobreposicao> frentes(@RequestParam(required = false) @Min(1) Integer legislatura,
                                                     @RequestParam(defaultValue = "20") @Min(2) int minimoMembros,
                                                     @RequestParam(defaultValue = "30") @Min(1) @Max(200) int limite);

        /** Órgãos onde as proposições ficam mais tempo paradas (passagens encerradas no ano). */
        @GetMapping("/gargalos")
        List<ConsultasResponse.Gargalo> gargalos(@RequestParam(required = false) @Min(2000) @Max(2100) Integer ano,
                                                 @RequestParam(required = false) @Size(max = 10) List<String> tipo,
                                                 @RequestParam(defaultValue = "20") @Min(1) int minimoPassagens);
    }

    @RequestMapping("/api")
    public interface Referencias {

        /** Valores para os filtros: legislaturas, UFs, partidos, temas, categorias, tipos, situações, comissões. */
        @GetMapping("/referencias")
        ConsultasResponse.Referencias referencias(@RequestParam(required = false) @Min(1) Integer legislatura);

        /** Busca global do cabeçalho. Aceita a identificação de proposições (ex.: "PL 1234/2024"). */
        @GetMapping("/busca")
        ConsultasResponse.Busca buscar(@RequestParam @Size(max = 100) String q,
                                       @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limite);

        /** Quando cada conjunto de dados foi atualizado e quanto há no banco. */
        @GetMapping("/sobre/dados")
        ConsultasResponse.SituacaoDados situacaoDados();
    }
}
