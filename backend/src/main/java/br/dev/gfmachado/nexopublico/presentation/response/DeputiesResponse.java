package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Respostas de /api/deputados. Valores em reais. */
public final class DeputiesResponse {

    private DeputiesResponse() {}

    /**
     * @param votingAttendance      Votos registrados ÷ votações nominais do Plenário em exercício.
     * @param partyLoyalty  Votos iguais à orientação do partido ÷ votações com orientação Sim/Não.
     * @param governmentAlignment    Votos iguais à orientação do Governo ÷ votações com orientação Sim/Não.
     * @param meetingAttendance      Presenças ÷ reuniões realizadas dos órgãos de que era membro.
     * @param submittedProposals Proposições que podem virar lei, como autor proponente.
     */
    public record Metrics(@JsonProperty("gasto") BigDecimal spent, @JsonProperty("lancamentos") int entries, @JsonProperty("presencaVotacoes") Common.Indicator votingAttendance,
                           @JsonProperty("fidelidadePartidaria") Common.Indicator partyLoyalty, @JsonProperty("alinhamentoGoverno") Common.Indicator governmentAlignment,
                           @JsonProperty("presencaReunioes") Common.Indicator meetingAttendance, @JsonProperty("proposicoesApresentadas") int submittedProposals,
                           @JsonProperty("proposicoesTransformadas") int enactedProposals) {}

    public record Medians(@JsonProperty("gasto") BigDecimal spent, @JsonProperty("presencaVotacoes") Double votingAttendance, @JsonProperty("fidelidadePartidaria") Double partyLoyalty,
                           @JsonProperty("alinhamentoGoverno") Double governmentAlignment, @JsonProperty("presencaReunioes") Double meetingAttendance, @JsonProperty("proposicoesApresentadas") Double submittedProposals) {}

    /** @param monthlySpending Gasto mês a mês do ano mais recente com dados na legislatura; null sem gastos. */
    public record Listing(int id, @JsonProperty("nome") String name, @JsonProperty("partido") String party, @JsonProperty("uf") String stateCode, @JsonProperty("situacao") String situation, @JsonProperty("urlFoto") String photoUrl,
                           @JsonProperty("metricas") Metrics metrics, @JsonProperty("gastoMensal") MonthlySpending monthlySpending) {}

    /** @param values 12 valores em reais, de janeiro a dezembro. */
    public record MonthlySpending(@JsonProperty("ano") int year, @JsonProperty("valores") List<BigDecimal> values) {}

    /**
     * Valores de cada métrica entre os deputados da legislatura, em ordem crescente (a base das medianas da Câmara):
     * gasto em reais; percentuais de 0 a 100.
     */
    public record Distribution(@JsonProperty("legislatura") int term, @JsonProperty("gasto") List<BigDecimal> spent, @JsonProperty("presencaVotacoes") List<Double> votingAttendance,
                               @JsonProperty("fidelidadePartidaria") List<Double> partyLoyalty, @JsonProperty("alinhamentoGoverno") List<Double> governmentAlignment,
                               @JsonProperty("presencaReunioes") List<Double> meetingAttendance, @JsonProperty("proposicoesApresentadas") List<Double> submittedProposals) {}

    public record Mandate(@JsonProperty("legislatura") int term, @JsonProperty("partido") String party, @JsonProperty("uf") String stateCode, @JsonProperty("situacao") String situation, @JsonProperty("condicao") String condition,
                          @JsonProperty("inicio") LocalDate start, @JsonProperty("fim") LocalDate end) {}

    public record Birthplace(@JsonProperty("uf") String stateCode, @JsonProperty("municipio") String city) {}

    public record Comparison(@JsonProperty("camara") Medians chamber, @JsonProperty("partido") Medians party) {}

    public record Profile(int id, @JsonProperty("nome") String name, @JsonProperty("nomeCivil") String civilName, @JsonProperty("sexo") String sex, @JsonProperty("nascimento") LocalDate birth, @JsonProperty("falecimento") LocalDate death,
                         @JsonProperty("naturalidade") Birthplace birthplace, String email, String website, @JsonProperty("redesSociais") List<String> socialNetworks,
                         @JsonProperty("urlFoto") String photoUrl, @JsonProperty("legislaturaInicial") Integer initialTerm, @JsonProperty("legislaturaFinal") Integer finalTerm, @JsonProperty("mandatoAtual") Mandate currentMandate,
                         @JsonProperty("legislatura") int term, @JsonProperty("metricas") Metrics metrics, @JsonProperty("comparacao") Comparison comparison, @JsonProperty("frentes") int fronts, @JsonProperty("comissoesAtuais") int currentCommittees,
                         @JsonProperty("relatorias") int rapporteurships) {}

    /** @param divergedFromParty Votou diferente da orientação Sim/Não do partido. */
    public record Vote(@JsonProperty("votacaoId") String votingEventId, @JsonProperty("data") LocalDate date, @JsonProperty("orgao") String body, @JsonProperty("descricao") String description, @JsonProperty("proposicao") Common.LegislativeProposalRef proposal,
                       @JsonProperty("voto") String vote, @JsonProperty("orientacaoPartido") String partyGuidanceVote, @JsonProperty("orientacaoGoverno") String governmentGuidance, @JsonProperty("divergiuDoPartido") boolean divergedFromParty,
                       @JsonProperty("aprovada") Boolean approved, @JsonProperty("resultado") String result) {}

    public record Authorship(@JsonProperty("proposicaoId") int proposalId, @JsonProperty("titulo") String title, @JsonProperty("ementa") String synopsis, @JsonProperty("apresentacao") LocalDateTime submission, @JsonProperty("situacao") String situation,
                          @JsonProperty("proponente") boolean proponent, @JsonProperty("ordemAssinatura") int signatureOrder) {}

    public record BodyRole(@JsonProperty("orgao") Common.LegislativeBodyRef body, @JsonProperty("cargo") String role, @JsonProperty("inicio") LocalDate start, @JsonProperty("fim") LocalDate end, @JsonProperty("atual") boolean current) {}

    public record FrontMember(@JsonProperty("frente") Common.ParliamentaryFrontRef front, @JsonProperty("cargo") String role) {}

    public record Activity(@JsonProperty("legislatura") int term, @JsonProperty("orgaos") List<BodyRole> bodies, @JsonProperty("frentes") List<FrontMember> fronts, @JsonProperty("relatorias") int rapporteurships) {}

    /** @param agreement Percentage das votações em comum (Sim/Não) com o mesmo voto. */
    public record SimilarDeputy(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("concordancia") double agreement, @JsonProperty("votacoesEmComum") int votingEventsInCommon) {}

    public record ComparedPair(@JsonProperty("deputadoA") int deputyA, @JsonProperty("deputadoB") int deputyB, @JsonProperty("concordancia") Double agreement, @JsonProperty("votacoesEmComum") int votingEventsInCommon) {}

    public record DeputyComparison(@JsonProperty("legislatura") int term, @JsonProperty("deputados") List<Profile> deputies, @JsonProperty("concordancia") List<ComparedPair> agreement,
                                      @JsonProperty("ano") Integer year, @JsonProperty("gastos") List<ComparedSpending> spending) {}

    /** Spending de um deputado comparado no ano, por categoria. */
    public record ComparedSpending(@JsonProperty("deputadoId") int deputyId, @JsonProperty("porCategoria") List<DeputySpendingResponse.Category> byCategory) {}
}
