package br.dev.gfmachado.nexopublico.presentation.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Respostas de /api/deputados. Valores em reais. */
public final class DeputadosResponse {

    private DeputadosResponse() {}

    /**
     * @param presencaVotacoes      Votos registrados ÷ votações nominais do Plenário em exercício.
     * @param fidelidadePartidaria  Votos iguais à orientação do partido ÷ votações com orientação Sim/Não.
     * @param alinhamentoGoverno    Votos iguais à orientação do Governo ÷ votações com orientação Sim/Não.
     * @param presencaReunioes      Presenças ÷ reuniões realizadas dos órgãos de que era membro.
     * @param proposicoesApresentadas Proposições que podem virar lei, como autor proponente.
     */
    public record Metricas(BigDecimal gasto, int lancamentos, Comum.Indicador presencaVotacoes,
                           Comum.Indicador fidelidadePartidaria, Comum.Indicador alinhamentoGoverno,
                           Comum.Indicador presencaReunioes, int proposicoesApresentadas,
                           int proposicoesTransformadas) {}

    public record Medianas(BigDecimal gasto, Double presencaVotacoes, Double fidelidadePartidaria,
                           Double alinhamentoGoverno, Double presencaReunioes, Double proposicoesApresentadas) {}

    /** @param gastoMensal Gasto mês a mês do ano mais recente com dados na legislatura; null sem gastos. */
    public record Listagem(int id, String nome, String partido, String uf, String situacao, String urlFoto,
                           Metricas metricas, GastoMensal gastoMensal) {}

    /** @param valores 12 valores em reais, de janeiro a dezembro. */
    public record GastoMensal(int ano, List<BigDecimal> valores) {}

    /**
     * Valores de cada métrica entre os deputados da legislatura, em ordem crescente (a base das medianas da Câmara):
     * gasto em reais; percentuais de 0 a 100.
     */
    public record Distribuicao(int legislatura, List<BigDecimal> gasto, List<Double> presencaVotacoes,
                               List<Double> fidelidadePartidaria, List<Double> alinhamentoGoverno,
                               List<Double> presencaReunioes, List<Double> proposicoesApresentadas) {}

    public record Mandato(int legislatura, String partido, String uf, String situacao, String condicao,
                          LocalDate inicio, LocalDate fim) {}

    public record Naturalidade(String uf, String municipio) {}

    public record Comparacao(Medianas camara, Medianas partido) {}

    public record Perfil(int id, String nome, String nomeCivil, String sexo, LocalDate nascimento, LocalDate falecimento,
                         Naturalidade naturalidade, String email, String website, List<String> redesSociais,
                         String urlFoto, Integer legislaturaInicial, Integer legislaturaFinal, Mandato mandatoAtual,
                         int legislatura, Metricas metricas, Comparacao comparacao, int frentes, int comissoesAtuais,
                         int relatorias) {}

    /** @param divergiuDoPartido Votou diferente da orientação Sim/Não do partido. */
    public record Voto(String votacaoId, LocalDate data, String orgao, String descricao, Comum.ProposicaoRef proposicao,
                       String voto, String orientacaoPartido, String orientacaoGoverno, boolean divergiuDoPartido,
                       Boolean aprovada, String resultado) {}

    public record Autoria(int proposicaoId, String titulo, String ementa, LocalDateTime apresentacao, String situacao,
                          boolean proponente, int ordemAssinatura) {}

    public record CargoOrgao(Comum.OrgaoRef orgao, String cargo, LocalDate inicio, LocalDate fim, boolean atual) {}

    public record FrenteMembro(Comum.FrenteRef frente, String cargo) {}

    public record Atuacao(int legislatura, List<CargoOrgao> orgaos, List<FrenteMembro> frentes, int relatorias) {}

    /** @param concordancia Percentual das votações em comum (Sim/Não) com o mesmo voto. */
    public record Semelhante(Comum.DeputadoRef deputado, double concordancia, int votacoesEmComum) {}

    public record ParComparado(int deputadoA, int deputadoB, Double concordancia, int votacoesEmComum) {}

    public record ComparacaoDeputados(int legislatura, List<Perfil> deputados, List<ParComparado> concordancia,
                                      Integer ano, List<GastosComparados> gastos) {}

    /** Gastos de um deputado comparado no ano, por categoria. */
    public record GastosComparados(int deputadoId, List<GastosDeputadoResponse.Categoria> porCategoria) {}
}
