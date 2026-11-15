package br.dev.gfmachado.nexopublico.presentation.request;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.BindParam;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Query params das consultas públicas. Todos opcionais; os padrões são aplicados nos mappers.
 * Paginação: pagina ≥ 1 (padrão 1), itens de 1 a 50 (padrão 20).
 */
public final class QueriesRequest {

    private QueriesRequest() {}

    /**
     * @param party     Sigla do partido atual.
     * @param inOffice Só deputados em exercício.
     * @param sortBy  nome, gasto, presenca, fidelidade, alinhamentoGoverno ou proposicoes.
     * @param order       asc ou desc (padrão: asc para nome, desc para métricas).
     */
    public record Deputies(
            @BindParam("legislatura") @Parameter(name = "legislatura") @Min(1) @Max(99) Integer term,
            @BindParam("nome") @Parameter(name = "nome") @Size(max = 80) String name,
            @BindParam("partido") @Parameter(name = "partido") @Size(max = 20) String party,
            @BindParam("uf") @Parameter(name = "uf") @Pattern(regexp = "[A-Za-z]{2}") String stateCode,
            @BindParam("sexo") @Parameter(name = "sexo") @Pattern(regexp = "[MFmf]") String sex,
            @BindParam("emExercicio") @Parameter(name = "emExercicio") Boolean inOffice,
            @BindParam("ordenarPor") @Parameter(name = "ordenarPor") @Pattern(regexp = "nome|gasto|presenca|fidelidade|alinhamentoGoverno|proposicoes") String sortBy,
            @BindParam("ordem") @Parameter(name = "ordem") @Pattern(regexp = "asc|desc") String order,
            @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page,
            @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /** @param divergences Só votos diferentes da orientação Sim/Não do partido. */
    public record DeputyVotes(@BindParam("ano") @Parameter(name = "ano") @Min(2000) @Max(2100) Integer year, @BindParam("divergencias") @Parameter(name = "divergencias") Boolean divergences,
                                @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /** @param kind Sigla do tipo (PL, PEC...). */
    public record DeputyProposals(@BindParam("tipo") @Parameter(name = "tipo") @Size(max = 10) String kind, @BindParam("proponente") @Parameter(name = "proponente") Boolean proponent,
                                      @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    public record Spending(@BindParam("ano") @Parameter(name = "ano") @Min(2008) @Max(2100) Integer year, @BindParam("mes") @Parameter(name = "mes") @Min(1) @Max(12) Integer month, @BindParam("partido") @Parameter(name = "partido") @Size(max = 20) String party,
                         @BindParam("uf") @Parameter(name = "uf") @Pattern(regexp = "[A-Za-z]{2}") String stateCode, @BindParam("categoria") @Parameter(name = "categoria") @Min(1) Integer category) {}

    /** @param search Nome ou início do CNPJ/CPF. */
    public record Suppliers(@BindParam("ano") @Parameter(name = "ano") @Min(2008) @Max(2100) Integer year, @BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search, @BindParam("categoria") @Parameter(name = "categoria") @Min(1) Integer category,
                               @BindParam("pagina") @Parameter(name = "pagina") @Min(1) @Max(2000) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /**
     * @param startDate Padrão: 90 dias antes do fim (1 ano com busca ou proposição).
     * @param endDate    Padrão: a votação mais recente da base, sem passar de hoje. Intervalo máximo: 1 ano.
     * @param body      Sigla do órgão (ex.: PLEN).
     * @param result  aprovada, rejeitada, texto-mantido ou texto-suprimido.
     * @param narrow  Só nominais decididas por até 10% dos votos.
     * @param proposal Id da proposição votada.
     */
    public record VotingEvents(@BindParam("dataInicio") @Parameter(name = "dataInicio") LocalDate startDate, @BindParam("dataFim") @Parameter(name = "dataFim") LocalDate endDate, @BindParam("orgao") @Parameter(name = "orgao") @Size(max = 30) String body,
                           @BindParam("resultado") @Parameter(name = "resultado") @Pattern(regexp = "aprovada|rejeitada|texto-mantido|texto-suprimido") String result, Boolean nominal, @BindParam("apertadas") @Parameter(name = "apertadas") Boolean narrow,
                           @BindParam("proposicao") @Parameter(name = "proposicao") @Min(1) Integer proposal, @BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search,
                           @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /**
     * @param q             Texto na ementa e nas palavras-chave (aceita "aspas" e -exclusão).
     * @param kind          Uma ou mais siglas (tipo=PL&tipo=PEC). Sem tipo: só os que podem virar lei
     *                      (PL, PLP, PEC, MPV, PDL); documentos acessórios (REQ, PRL, EMC...) exigem tipo explícito.
     * @param author         Id do deputado autor.
     * @param authorParty  Sigla do partido de um deputado autor na data da apresentação.
     * @param theme          Código do tema (ver /api/referencias).
     * @param situation      Código da situação (ver /api/referencias).
     * @param body         Id do órgão onde está agora.
     * @param stalledForDays  Sem movimentação há pelo menos N dias.
     * @param sortBy    relevancia (padrão com q), apresentacao (padrão sem q) ou ultimaTramitacao.
     */
    public record LegislativeProposals(@Size(max = 200) String q, @BindParam("tipo") @Parameter(name = "tipo") @Size(max = 10) List<@Size(max = 10) String> kind,
                              @BindParam("ano") @Parameter(name = "ano") @Min(1900) @Max(2100) Integer year, @BindParam("numero") @Parameter(name = "numero") @Min(1) Integer number, @BindParam("autor") @Parameter(name = "autor") @Min(1) Integer author,
                              @BindParam("partidoAutor") @Parameter(name = "partidoAutor") @Size(max = 20) String authorParty, @BindParam("tema") @Parameter(name = "tema") @Min(1) Integer theme, @BindParam("situacao") @Parameter(name = "situacao") @Min(1) Integer situation,
                              @BindParam("orgao") @Parameter(name = "orgao") @Min(1) Integer body, @BindParam("paradaHaDias") @Parameter(name = "paradaHaDias") @Min(1) @Max(20000) Integer stalledForDays,
                              @BindParam("apresentacaoInicio") @Parameter(name = "apresentacaoInicio") LocalDate submissionStart, @BindParam("apresentacaoFim") @Parameter(name = "apresentacaoFim") LocalDate submissionEnd,
                              @BindParam("ordenarPor") @Parameter(name = "ordenarPor") @Pattern(regexp = "relevancia|apresentacao|ultimaTramitacao") String sortBy,
                              @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /** @param activeOnes Padrão: true (órgãos em funcionamento e com membros). */
    public record LegislativeBodies(@BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search, @BindParam("tipo") @Parameter(name = "tipo") @Min(1) Integer kind, @BindParam("ativos") @Parameter(name = "ativos") Boolean activeOnes,
                         @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /**
     * @param startDate Padrão: hoje; sem eventos de hoje em diante na base, a segunda-feira da semana do último evento.
     * @param endDate    Padrão: 7 dias depois do início. Intervalo máximo: 1 ano.
     */
    public record LegislativeEvents(@BindParam("dataInicio") @Parameter(name = "dataInicio") LocalDate startDate, @BindParam("dataFim") @Parameter(name = "dataFim") LocalDate endDate, @BindParam("orgao") @Parameter(name = "orgao") @Size(max = 30) String body, @BindParam("tipo") @Parameter(name = "tipo") @Size(max = 60) String kind,
                          @BindParam("situacao") @Parameter(name = "situacao") @Size(max = 40) String situation, @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    public record ParliamentaryFronts(@BindParam("legislatura") @Parameter(name = "legislatura") @Min(1) @Max(99) Integer term, @BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search,
                          @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}
}
