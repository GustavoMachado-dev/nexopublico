package br.dev.gfmachado.nexopublico.presentation.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Respostas de /api/deputados. Valores em reais. */
public final class DeputiesResponse {

    private DeputiesResponse() {}

    /**
     * @param presencaVotacoes      Votos registrados ÷ votações nominais do Plenário em exercício.
     * @param fidelidadePartidaria  Votos iguais à orientação do partido ÷ votações com orientação Sim/Não.
     * @param alinhamentoGoverno    Votos iguais à orientação do Governo ÷ votações com orientação Sim/Não.
     * @param presencaReunioes      Presenças ÷ reuniões realizadas dos órgãos de que era membro.
     * @param proposicoesApresentadas Proposições que podem virar lei, como autor proponente.
     */
    public record Metrics(BigDecimal gasto, int lancamentos, Common.Indicator presencaVotacoes,
                           Common.Indicator fidelidadePartidaria, Common.Indicator alinhamentoGoverno,
                           Common.Indicator presencaReunioes, int proposicoesApresentadas,
                           int proposicoesTransformadas) {}

    public record Medians(BigDecimal gasto, Double presencaVotacoes, Double fidelidadePartidaria,
                           Double alinhamentoGoverno, Double presencaReunioes, Double proposicoesApresentadas) {}

    /** @param gastoMensal Gasto mês a mês do ano mais recente com dados na legislatura; null sem gastos. */
    public record Listing(int id, String nome, String partido, String uf, String situacao, String urlFoto,
                           Metrics metricas, MonthlySpending gastoMensal) {}

    /** @param valores 12 valores em reais, de janeiro a dezembro. */
    public record MonthlySpending(int ano, List<BigDecimal> valores) {}

    /**
     * Valores de cada métrica entre os deputados da legislatura, em ordem crescente (a base das medianas da Câmara):
     * gasto em reais; percentuais de 0 a 100.
     */
    public record Distribution(int legislatura, List<BigDecimal> gasto, List<Double> presencaVotacoes,
                               List<Double> fidelidadePartidaria, List<Double> alinhamentoGoverno,
                               List<Double> presencaReunioes, List<Double> proposicoesApresentadas) {}

    public record Mandate(int legislatura, String partido, String uf, String situacao, String condicao,
                          LocalDate inicio, LocalDate fim) {}

    public record Birthplace(String uf, String municipio) {}

    public record Comparison(Medians camara, Medians partido) {}

    public record Profile(int id, String nome, String nomeCivil, String sexo, LocalDate nascimento, LocalDate falecimento,
                         Birthplace naturalidade, String email, String website, List<String> redesSociais,
                         String urlFoto, Integer legislaturaInicial, Integer legislaturaFinal, Mandate mandatoAtual,
                         int legislatura, Metrics metricas, Comparison comparacao, int frentes, int comissoesAtuais,
                         int relatorias) {}

    /** @param divergiuDoPartido Votou diferente da orientação Sim/Não do partido. */
    public record Vote(String votacaoId, LocalDate data, String orgao, String descricao, Common.LegislativeProposalRef proposicao,
                       String voto, String orientacaoPartido, String orientacaoGoverno, boolean divergiuDoPartido,
                       Boolean aprovada, String resultado) {}

    public record Authorship(int proposicaoId, String titulo, String ementa, LocalDateTime apresentacao, String situacao,
                          boolean proponente, int ordemAssinatura) {}

    public record BodyRole(Common.LegislativeBodyRef orgao, String cargo, LocalDate inicio, LocalDate fim, boolean atual) {}

    public record FrontMember(Common.ParliamentaryFrontRef frente, String cargo) {}

    public record Activity(int legislatura, List<BodyRole> orgaos, List<FrontMember> frentes, int relatorias) {}

    /** @param concordancia Percentage das votações em comum (Sim/Não) com o mesmo voto. */
    public record SimilarDeputy(Common.DeputyRef deputado, double concordancia, int votacoesEmComum) {}

    public record ComparedPair(int deputadoA, int deputadoB, Double concordancia, int votacoesEmComum) {}

    public record DeputyComparison(int legislatura, List<Profile> deputados, List<ComparedPair> concordancia,
                                      Integer ano, List<ComparedSpending> gastos) {}

    /** Spending de um deputado comparado no ano, por categoria. */
    public record ComparedSpending(int deputadoId, List<DeputySpendingResponse.Category> porCategoria) {}
}
