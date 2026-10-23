package br.dev.gfmachado.nexopublico.core.model.consulta;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Modelos de consulta de deputados. Ids são os da Câmara; valores em centavos; métricas como contagens. */
public final class DeputadosConsulta {

    private DeputadosConsulta() {}

    public enum Ordem { NOME, GASTO, PRESENCA, FIDELIDADE, ALINHAMENTO_GOVERNO, PROPOSICOES }

    /**
     * @param emExercicio Só quem está em exercício no último registro da legislatura.
     * @param partido     Sigla do partido atual.
     */
    public record Filtro(int legislatura, String nome, String partido, String uf, String sexo, Boolean emExercicio,
                         Ordem ordem, boolean decrescente, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    /** Contagens de atividade numa legislatura (somadas sobre os anos de leitura.resumo_deputado). */
    public record Metricas(long gasto, int lancamentos, int votacoesEmExercicio, int votosRegistrados,
                           int comOrientacaoPartido, int fieisAoPartido, int comOrientacaoGoverno,
                           int alinhadosAoGoverno, int reunioesComoMembro, int presencasEmReunioes,
                           int proposicoesApresentadas, int proposicoesTransformadas) {

        public static final Metricas VAZIA = new Metricas(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    /** Medianas entre os deputados de um grupo (a Câmara inteira ou um partido); percentuais com uma casa. */
    public record Medianas(Long gasto, Double presencaVotacoes, Double fidelidade, Double alinhamentoGoverno,
                           Double presencaReunioes, Double proposicoesApresentadas) {}

    /** @param gastoMensal Gasto de cada mês (centavos) do ano mais recente com dados na legislatura; null sem gastos. */
    public record Listagem(int id, String nome, String partido, String uf, String situacao, Metricas metricas,
                           GastoMensal gastoMensal) {
        public Listagem comGastoMensal(GastoMensal g) {
            return new Listagem(id, nome, partido, uf, situacao, metricas, g);
        }
    }

    /** @param centavos 12 valores, de janeiro a dezembro. */
    public record GastoMensal(int ano, List<Long> centavos) {}

    /**
     * Valores de cada métrica entre os deputados da legislatura, em ordem crescente: a mesma base das medianas
     * ({@link Medianas}). Gasto em centavos; percentuais de 0 a 100, com uma casa.
     */
    public record Distribuicao(int legislatura, List<Long> gasto, List<Double> presencaVotacoes, List<Double> fidelidade,
                               List<Double> alinhamentoGoverno, List<Double> presencaReunioes,
                               List<Double> proposicoesApresentadas) {}

    public record Mandato(int legislatura, String partido, Integer partidoId, String uf, String situacao,
                          String condicao, LocalDate inicio, LocalDate fim) {}

    public record Perfil(int id, String nome, String nomeCivil, String sexo, LocalDate nascimento,
                         LocalDate falecimento, String ufNascimento, String municipioNascimento, String email,
                         String website, List<String> redesSociais, Integer legislaturaInicial,
                         Integer legislaturaFinal, Mandato mandatoAtual, int legislatura, Metricas metricas,
                         int frentes, int comissoesAtuais, int relatorias) {}

    /** Perfil com as medianas para comparação. */
    public record PerfilComparado(Perfil perfil, Medianas medianasCamara, Medianas medianasPartido) {}

    public record Voto(String votacaoId, LocalDate data, String orgao, String descricao, Refs.ProposicaoRef proposicao,
                       String voto, String orientacaoPartido, String orientacaoGoverno, Boolean aprovada) {}

    public record FiltroVotos(int deputadoId, Integer ano, boolean soDivergencias, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record Autoria(int proposicaoId, String titulo, String ementa, LocalDateTime apresentacao,
                          String situacao, boolean proponente, int ordemAssinatura) {}

    public record FiltroAutorias(int deputadoId, String tipo, Boolean soProponente, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    public record CargoOrgao(int orgaoId, String sigla, String nome, String cargo, LocalDate inicio, LocalDate fim) {}

    public record FrenteMembro(int frenteId, String titulo, String cargo, int legislatura) {}

    public record Atuacao(List<CargoOrgao> orgaos, List<FrenteMembro> frentes, int relatorias) {}
}
