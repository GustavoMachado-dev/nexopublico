package br.dev.gfmachado.nexopublico.presentation.api;

import br.dev.gfmachado.nexopublico.infrastructure.seguranca.RateLimitFilter;
import br.dev.gfmachado.nexopublico.presentation.request.QueriesRequest;
import br.dev.gfmachado.nexopublico.presentation.response.QueriesResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/** Interfaces das consultas públicas além de deputados. Uma interface por funcionalidade. */
public final class QueriesApi {

    private QueriesApi() {}

    @Tag(name = "Gastos", description = "Cota parlamentar: panorama, fornecedores. Valores em reais.")
    @RequestMapping("/api")
    public interface Spending {

        @Operation(summary = "Panorama da cota parlamentar",
                description = "Totais, série mensal, categorias e rankings do ano (ou mês).")
        @GetMapping("/gastos")
        QueriesResponse.SpendingOverview panorama(@Valid @ParameterObject QueriesRequest.Spending request);

        @Operation(summary = "Fornecedores", description = "Os que mais receberam no ano, com busca por nome ou CNPJ/CPF.")
        @GetMapping("/fornecedores")
        PageResponse<QueriesResponse.Supplier> fornecedores(@Valid @ParameterObject QueriesRequest.Suppliers request);

        @Operation(summary = "Detalhe de um fornecedor",
                description = "Id interno (da lista de fornecedores): deputados que pagaram, série mensal e categorias.")
        @GetMapping("/fornecedores/{id}")
        QueriesResponse.SupplierDetail fornecedor(@PathVariable int id,
                                                       @RequestParam(required = false) @Min(2008) @Max(2100) Integer ano);
    }

    @Tag(name = "Votações")
    @RequestMapping("/api/votacoes")
    public interface VotingEvents {

        @Operation(summary = "Lista de votações", description = "Sem período: os 90 dias até a votação mais recente da base (1 ano com busca por texto ou "
                        + "proposição). Intervalo máximo: 1 ano.")
        @GetMapping
        PageResponse<QueriesResponse.VotingEvent> listar(@Valid @ParameterObject QueriesRequest.VotingEvents request);

        @Operation(summary = "Detalhe da votação",
                description = "Placar por partido, coesão, orientações, votos e dissidentes. Id ex.: 2313792-92.")
        @GetMapping("/{id}")
        QueriesResponse.VotingEventDetail detalhe(@PathVariable @Size(max = 30) String id);
    }

    @Tag(name = "Proposições")
    @RequestMapping("/api/proposicoes")
    public interface LegislativeProposals {

        @Operation(summary = "Busca de proposições",
                description = "Texto na ementa, tipo, autor, tema, situação, órgão e tempo parado.")
        @GetMapping
        PageResponse<QueriesResponse.LegislativeProposal> listar(@Valid @ParameterObject QueriesRequest.LegislativeProposals request);

        @Operation(summary = "Detalhe da proposição",
                description = "Autores, temas, tramitação e votações. Se ainda não estiver no banco, é pedida à Câmara "
                        + "e a resposta é 202 com Retry-After.")
        @GetMapping("/{id}")
        QueriesResponse.LegislativeProposalDetail detalhe(
                @PathVariable @Min(1) @Max(99_999_999) int id,
                // Posto pelo filtro de limite (IP do visitante); não é parâmetro da API.
                @Parameter(hidden = true) @RequestAttribute(name = RateLimitFilter.ATRIBUTO_CLIENTE, required = false)
                String cliente);
    }

    @Tag(name = "Partidos")
    @RequestMapping("/api/partidos")
    public interface Parties {

        @Operation(summary = "Partidos da legislatura", description = "Bancada, coesão, alinhamento com o governo e gastos.")
        @GetMapping
        List<QueriesResponse.Party> listar(@RequestParam(required = false) @Min(1) @Max(99) Integer legislatura);

        @Operation(summary = "Detalhe do partido", description = "Membros, entradas e saídas e bancada ao longo do tempo.")
        @GetMapping("/{id}")
        QueriesResponse.PartyDetail detalhe(@PathVariable int id,
                                                 @RequestParam(required = false) @Min(1) @Max(99) Integer legislatura);
    }

    @Tag(name = "Órgãos e agenda")
    @RequestMapping("/api")
    public interface LegislativeBodies {

        @Operation(summary = "Órgãos", description = "Comissões e demais órgãos; padrão: só os em funcionamento.")
        @GetMapping("/orgaos")
        PageResponse<QueriesResponse.LegislativeBody> listar(@Valid @ParameterObject QueriesRequest.LegislativeBodies request);

        @Operation(summary = "Detalhe do órgão",
                description = "Membros, reuniões realizadas e canceladas, presença média e proposições paradas.")
        @GetMapping("/orgaos/{id}")
        QueriesResponse.LegislativeBodyDetail detalhe(@PathVariable int id,
                                               @RequestParam(required = false) @Min(2000) @Max(2100) Integer ano);

        @Operation(summary = "Agenda", description = "Reuniões, sessões e audiências no período (padrão: 7 dias a partir de hoje; sem eventos de hoje em diante, a semana do último evento da base).")
        @GetMapping("/eventos")
        PageResponse<QueriesResponse.LegislativeEvent> eventos(@Valid @ParameterObject QueriesRequest.LegislativeEvents request);
    }

    @Tag(name = "Frentes parlamentares")
    @RequestMapping("/api/frentes")
    public interface ParliamentaryFronts {

        @Operation(summary = "Frentes da legislatura")
        @GetMapping
        PageResponse<QueriesResponse.ParliamentaryFront> listar(@Valid @ParameterObject QueriesRequest.ParliamentaryFronts request);

        @Operation(summary = "Detalhe da frente", description = "Coordenador, membros e membros por partido.")
        @GetMapping("/{id}")
        QueriesResponse.ParliamentaryFrontDetail detalhe(@PathVariable int id);
    }

    @Tag(name = "Análises")
    @RequestMapping("/api/analises")
    public interface Analyses {

        @Operation(summary = "Mapa de proximidade de voto",
                description = "Escalonamento multidimensional sobre a concordância nas votações do Plenário.")
        @GetMapping("/proximidade")
        QueriesResponse.ProximityMap proximidade(@RequestParam(required = false) @Min(1) @Max(99) Integer legislatura);

        @Operation(summary = "Sobreposição de frentes",
                description = "Pares de frentes com mais membros em comum (índice de Jaccard).")
        @GetMapping("/frentes")
        List<QueriesResponse.Overlap> frentes(@RequestParam(required = false) @Min(1) @Max(99) Integer legislatura,
                                                     @RequestParam(defaultValue = "20") @Min(2) @Max(513) int minimoMembros,
                                                     @RequestParam(defaultValue = "30") @Min(1) @Max(200) int limite);

        @Operation(summary = "Gargalos da tramitação",
                description = "Órgãos onde as proposições ficam mais tempo paradas (passagens encerradas no ano).")
        @GetMapping("/gargalos")
        List<QueriesResponse.Bottleneck> gargalos(@RequestParam(required = false) @Min(2000) @Max(2100) Integer ano,
                                                 @RequestParam(required = false) @Size(max = 10) List<@Pattern(regexp = "[A-Za-z]{1,10}") String> tipo,
                                                 @RequestParam(defaultValue = "20") @Min(1) @Max(1000) int minimoPassagens);

        @Operation(summary = "Laboratório de outliers da cota",
                description = "Distribuição dos lançamentos de cada categoria de despesa no ano e o limite a partir do "
                        + "qual um valor é incomum para a categoria, pelo método escolhido. metodo: MAD (parametro 2.5, "
                        + "3, 3.5 ou 5), IQR (1.5 ou 3) ou PERCENTIL (95, 99, 99.5 ou 99.9); escala: VALOR ou LOG. "
                        + "O padrão (MAD 3.5, VALOR) é a regra \"acima do padrão\" do site. Valor incomum não indica "
                        + "irregularidade. Com categoria, inclui o histograma dela.")
        @GetMapping("/outliers")
        QueriesResponse.OutlierLab outliers(@RequestParam(required = false) @Min(2000) @Max(2100) Integer ano,
                                                       @RequestParam(required = false) @Min(1) Integer categoria,
                                                       @RequestParam(defaultValue = "MAD") String metodo,
                                                       @RequestParam(required = false) Double parametro,
                                                       @RequestParam(defaultValue = "VALOR") String escala);

        @Operation(summary = "Lançamentos incomuns",
                description = "Lançamentos acima do limite da própria categoria, no mesmo critério de /outliers. "
                        + "ordem: razao (valor ÷ limite, padrão), valor ou data.")
        @GetMapping("/outliers/lancamentos")
        PageResponse<QueriesResponse.UnusualEntry> lancamentosIncomuns(
                @RequestParam(required = false) @Min(2000) @Max(2100) Integer ano,
                @RequestParam(required = false) @Min(1) Integer categoria,
                @RequestParam(defaultValue = "MAD") String metodo,
                @RequestParam(required = false) Double parametro,
                @RequestParam(defaultValue = "VALOR") String escala,
                @RequestParam(defaultValue = "razao") @Pattern(regexp = "razao|valor|data") String ordem,
                @RequestParam(required = false) @Min(1) @Max(2000) Integer pagina,
                @RequestParam(required = false) @Min(1) @Max(100) Integer itens);
    }

    @Tag(name = "Referências")
    @RequestMapping("/api")
    public interface References {

        @Operation(summary = "Valores para os filtros",
                description = "Legislaturas, UFs, partidos, temas, categorias, tipos, situações e comissões.")
        @GetMapping("/referencias")
        QueriesResponse.References referencias(@RequestParam(required = false) @Min(1) @Max(99) Integer legislatura);

        @Operation(summary = "Busca global",
                description = "Deputados, proposições, partidos, órgãos, frentes e fornecedores. Aceita a identificação "
                        + "de proposições (ex.: \"PL 1234/2024\").")
        @GetMapping("/busca")
        QueriesResponse.Search buscar(@RequestParam @Size(max = 100) String q,
                                       @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limite);

        @Operation(summary = "Situação dos dados", description = "Quando cada conjunto foi atualizado e quanto há no banco.")
        @GetMapping("/sobre/dados")
        QueriesResponse.DataStatus situacaoDados();

        @Operation(summary = "Situação da fonte",
                description = "Se a API e o portal de arquivos da Câmara respondem (verificados a cada 5 minutos), até "
                        + "quando vão os dados exibidos e quais arquivos tiveram a carga recusada ou mudaram de formato. "
                        + "O site responde do banco próprio mesmo com a Câmara fora do ar.")
        @GetMapping("/sobre/fonte")
        QueriesResponse.SourceStatus situacaoFonte();

        @Operation(summary = "Visitas ao site",
                description = "Visitas (navegadores distintos por dia) e páginas vistas de hoje, da semana, do mês e do ano "
                        + "correntes (horário de Brasília) e o total. Num período maior que um dia, as visitas são a soma "
                        + "das visitas diárias. Nenhum IP é guardado: o navegador é reconhecido só dentro do dia, por um "
                        + "hash com sal diário descartado. Em origens, os últimos 30 dias: visitas por origem (host do "
                        + "Referer da primeira página do dia; o Referer falta com frequência e pode ser falsificado) e "
                        + "requisições de arquivos que não são páginas (imagens de prévia, sitemaps, feeds, downloads).")
        @GetMapping("/sobre/visitas")
        QueriesResponse.Visits visitas();

        @Operation(summary = "Público cadastrado",
                description = "Contas com perfil completo por UF, faixa etária (anos completos na data de hoje) e perfil de "
                        + "uso declarado. Grupos com menos de 5 contas são somados em OUTROS; com menos de 5 contas no "
                        + "total, nada é publicado (total nulo).")
        @GetMapping("/sobre/publico")
        QueriesResponse.PublicStats publico();
    }
}
