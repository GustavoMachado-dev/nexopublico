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
 * Query params of the public queries. All optional; the defaults are applied in the mappers.
 * Pagination: {@code pagina} ≥ 1 (default 1), {@code itens} from 1 to 50 (default 20).
 */
public final class QueriesRequest {

    private QueriesRequest() {}

    /**
     * @param party    Acronym of the current party.
     * @param inOffice Only deputies currently in office.
     * @param sortBy   nome, gasto, presenca, fidelidade, alinhamentoGoverno or proposicoes.
     * @param order    asc or desc (default: asc for nome, desc for metrics).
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

    /** @param divergences Only votes that differ from the party's Sim/Não guidance. */
    public record DeputyVotes(@BindParam("ano") @Parameter(name = "ano") @Min(2000) @Max(2100) Integer year, @BindParam("divergencias") @Parameter(name = "divergencias") Boolean divergences,
                                @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /** @param kind Type acronym (PL, PEC...). */
    public record DeputyProposals(@BindParam("tipo") @Parameter(name = "tipo") @Size(max = 10) String kind, @BindParam("proponente") @Parameter(name = "proponente") Boolean proponent,
                                      @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    public record Spending(@BindParam("ano") @Parameter(name = "ano") @Min(2008) @Max(2100) Integer year, @BindParam("mes") @Parameter(name = "mes") @Min(1) @Max(12) Integer month, @BindParam("partido") @Parameter(name = "partido") @Size(max = 20) String party,
                         @BindParam("uf") @Parameter(name = "uf") @Pattern(regexp = "[A-Za-z]{2}") String stateCode, @BindParam("categoria") @Parameter(name = "categoria") @Min(1) Integer category) {}

    /** @param search Name or beginning of the CNPJ/CPF. */
    public record Suppliers(@BindParam("ano") @Parameter(name = "ano") @Min(2008) @Max(2100) Integer year, @BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search, @BindParam("categoria") @Parameter(name = "categoria") @Min(1) Integer category,
                               @BindParam("pagina") @Parameter(name = "pagina") @Min(1) @Max(2000) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /**
     * @param startDate Default: 90 days before the end (1 year with a search or proposal).
     * @param endDate   Default: the most recent voting event in the database, not later than today. Maximum range:
     *                  1 year.
     * @param body      Legislative body acronym (e.g. PLEN).
     * @param result    aprovada, rejeitada, texto-mantido or texto-suprimido.
     * @param narrow    Only roll-call votes decided by up to 10% of the votes.
     * @param proposal  Id of the legislative proposal voted on.
     */
    public record VotingEvents(@BindParam("dataInicio") @Parameter(name = "dataInicio") LocalDate startDate, @BindParam("dataFim") @Parameter(name = "dataFim") LocalDate endDate, @BindParam("orgao") @Parameter(name = "orgao") @Size(max = 30) String body,
                           @BindParam("resultado") @Parameter(name = "resultado") @Pattern(regexp = "aprovada|rejeitada|texto-mantido|texto-suprimido") String result, Boolean nominal, @BindParam("apertadas") @Parameter(name = "apertadas") Boolean narrow,
                           @BindParam("proposicao") @Parameter(name = "proposicao") @Min(1) Integer proposal, @BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search,
                           @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /**
     * @param q              Text in the synopsis and keywords (accepts "quotes" and -exclusion).
     * @param kind           One or more acronyms (tipo=PL&tipo=PEC). Without a type: only those that can become law
     *                       (PL, PLP, PEC, MPV, PDL); ancillary documents (REQ, PRL, EMC...) require an explicit type.
     * @param author         Id of the author deputy.
     * @param authorParty    Party acronym of an author deputy on the submission date.
     * @param theme          Topic code (see /api/referencias).
     * @param situation      Situation code (see /api/referencias).
     * @param body           Id of the legislative body where it currently is.
     * @param stalledForDays No activity for at least N days.
     * @param sortBy         relevancia (default with q), apresentacao (default without q) or ultimaTramitacao.
     */
    public record LegislativeProposals(@Size(max = 200) String q, @BindParam("tipo") @Parameter(name = "tipo") @Size(max = 10) List<@Size(max = 10) String> kind,
                              @BindParam("ano") @Parameter(name = "ano") @Min(1900) @Max(2100) Integer year, @BindParam("numero") @Parameter(name = "numero") @Min(1) Integer number, @BindParam("autor") @Parameter(name = "autor") @Min(1) Integer author,
                              @BindParam("partidoAutor") @Parameter(name = "partidoAutor") @Size(max = 20) String authorParty, @BindParam("tema") @Parameter(name = "tema") @Min(1) Integer theme, @BindParam("situacao") @Parameter(name = "situacao") @Min(1) Integer situation,
                              @BindParam("orgao") @Parameter(name = "orgao") @Min(1) Integer body, @BindParam("paradaHaDias") @Parameter(name = "paradaHaDias") @Min(1) @Max(20000) Integer stalledForDays,
                              @BindParam("apresentacaoInicio") @Parameter(name = "apresentacaoInicio") LocalDate submissionStart, @BindParam("apresentacaoFim") @Parameter(name = "apresentacaoFim") LocalDate submissionEnd,
                              @BindParam("ordenarPor") @Parameter(name = "ordenarPor") @Pattern(regexp = "relevancia|apresentacao|ultimaTramitacao") String sortBy,
                              @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /** @param activeOnes Default: true (legislative bodies that are active and have members). */
    public record LegislativeBodies(@BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search, @BindParam("tipo") @Parameter(name = "tipo") @Min(1) Integer kind, @BindParam("ativos") @Parameter(name = "ativos") Boolean activeOnes,
                         @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    /**
     * @param startDate Default: today; with no events from today on in the database, the Monday of the latest
     *                  event's week.
     * @param endDate   Default: 7 days after the start. Maximum range: 1 year.
     */
    public record LegislativeEvents(@BindParam("dataInicio") @Parameter(name = "dataInicio") LocalDate startDate, @BindParam("dataFim") @Parameter(name = "dataFim") LocalDate endDate, @BindParam("orgao") @Parameter(name = "orgao") @Size(max = 30) String body, @BindParam("tipo") @Parameter(name = "tipo") @Size(max = 60) String kind,
                          @BindParam("situacao") @Parameter(name = "situacao") @Size(max = 40) String situation, @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}

    public record ParliamentaryFronts(@BindParam("legislatura") @Parameter(name = "legislatura") @Min(1) @Max(99) Integer term, @BindParam("busca") @Parameter(name = "busca") @Size(max = 80) String search,
                          @BindParam("pagina") @Parameter(name = "pagina") @Min(1) Integer page, @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50) Integer items) {}
}
