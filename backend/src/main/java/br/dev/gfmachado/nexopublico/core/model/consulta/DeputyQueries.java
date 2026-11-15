package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de deputados. Ids são os da Câmara; valores em centavos; métricas como contagens. */
public final class DeputyQueries {

    private DeputyQueries() {}

    public enum SortOrder { NOME, GASTO, PRESENCA, FIDELIDADE, ALINHAMENTO_GOVERNO, PROPOSICOES }

    /**
     * @param emExercicio Só quem está em exercício no último registro da legislatura.
     * @param partido     Sigla do partido atual.
     */
    public record Filter(int legislatura, String nome, String partido, String uf, String sexo, Boolean emExercicio,
                         SortOrder ordem, boolean decrescente, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    /** Contagens de atividade numa legislatura (somadas sobre os anos de leitura.resumo_deputado). */
    public record Metrics(long gasto, int lancamentos, int votacoesEmExercicio, int votosRegistrados,
                           int comOrientacaoPartido, int fieisAoPartido, int comOrientacaoGoverno,
                           int alinhadosAoGoverno, int reunioesComoMembro, int presencasEmReunioes,
                           int proposicoesApresentadas, int proposicoesTransformadas) {

        public static final Metrics VAZIA = new Metrics(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Medians entre os deputados de um grupo (a Câmara inteira ou um partido); percentuais com uma casa. */
    public record Medians(Long gasto, Double presencaVotacoes, Double fidelidade, Double alinhamentoGoverno,
                           Double presencaReunioes, Double proposicoesApresentadas) {}

    /** @param gastoMensal Gasto de cada mês (centavos) do ano mais recente com dados na legislatura; null sem gastos. */
    public record Listing(int id, String nome, String partido, String uf, String situacao, Metrics metricas,
                           MonthlySpending gastoMensal) {
        public Listing comGastoMensal(MonthlySpending g) {
            return new Listing(id, nome, partido, uf, situacao, metricas, g);
        }
    }

    /** @param centavos 12 valores, de janeiro a dezembro. */
    public record MonthlySpending(int ano, List<Long> centavos) {}

    /**
     * Valores de cada métrica entre os deputados da legislatura, em ordem crescente: a mesma base das medianas
     * ({@link Medians}). Gasto em centavos; percentuais de 0 a 100, com uma casa.
     */
    public record Distribution(int legislatura, List<Long> gasto, List<Double> presencaVotacoes, List<Double> fidelidade,
                               List<Double> alinhamentoGoverno, List<Double> presencaReunioes,
                               List<Double> proposicoesApresentadas) {}

    public record Mandate(int legislatura, String partido, Integer partidoId, String uf, String situacao,
                          String condicao, LocalDate inicio, LocalDate fim) {}

    public record Profile(int id, String nome, String nomeCivil, String sexo, LocalDate nascimento,
                         LocalDate falecimento, String ufNascimento, String municipioNascimento, String email,
                         String website, List<String> redesSociais, Integer legislaturaInicial,
                         Integer legislaturaFinal, Mandate mandatoAtual, int legislatura, Metrics metricas,
                         int frentes, int comissoesAtuais, int relatorias) {}

    /** Profile com as medianas para comparação. */
    public record ComparedProfile(Profile perfil, Medians medianasCamara, Medians medianasPartido) {}

    public record Vote(String votacaoId, LocalDate data, String orgao, String descricao, Refs.LegislativeProposalRef proposicao,
                       String voto, String orientacaoPartido, String orientacaoGoverno, Boolean aprovada) {}

    public record VoteFilter(int deputadoId, Integer ano, boolean soDivergencias, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Authorship(int proposicaoId, String titulo, String ementa, LocalDateTime apresentacao,
                          String situacao, boolean proponente, int ordemAssinatura) {}

    public record AuthorshipFilter(int deputadoId, String tipo, Boolean soProponente, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record BodyRole(int orgaoId, String sigla, String nome, String cargo, LocalDate inicio, LocalDate fim) {}

    public record FrontMember(int frenteId, String titulo, String cargo, int legislatura) {}

    public record Activity(List<BodyRole> orgaos, List<FrontMember> frentes, int relatorias) {}
}
