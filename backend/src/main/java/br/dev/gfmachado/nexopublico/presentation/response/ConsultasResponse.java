package br.dev.gfmachado.nexopublico.presentation.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas de gastos, votações, proposições, partidos, órgãos, frentes, análises e referências. */
public final class ConsultasResponse {

    private ConsultasResponse() {}

    // ---------------------------------------------------------------- gastos

    public record ValorMes(int mes, BigDecimal total) {}

    public record Categoria(int id, String nome, BigDecimal total, int lancamentos) {}

    public record GastoDeputado(Comum.DeputadoRef deputado, BigDecimal total, int lancamentos) {}

    public record GastoPartido(String partido, BigDecimal total, int deputados, BigDecimal mediaPorDeputado) {}

    public record PanoramaGastos(int ano, Integer mes, BigDecimal total, long lancamentos, int deputados,
                                 BigDecimal mediaPorDeputado, List<ValorMes> serieMensal, List<Categoria> porCategoria,
                                 List<GastoDeputado> maioresDeputados, List<GastoPartido> porPartido) {}

    public record Fornecedor(int id, String nome, String cnpjCpf, BigDecimal total, int lancamentos, int deputados) {}

    public record FornecedorDetalhe(int id, String nome, String cnpjCpf, int ano, BigDecimal total, int lancamentos,
                                    List<GastoDeputado> porDeputado, List<ValorMes> serieMensal,
                                    List<Categoria> porCategoria) {}

    // ---------------------------------------------------------------- votações

    public record Placar(Integer sim, Integer nao, Integer outros) {}

    public record Votacao(String id, LocalDate data, String orgao, String descricao, Comum.ProposicaoRef proposicao,
                          Boolean aprovada, Placar placar, boolean nominal) {}

    public record Orientacao(String bancada, String orientacao) {}

    /** @param coesao Índice de Rice (0 = dividida ao meio, 1 = unânime); null sem votos Sim/Não. */
    public record PartidoNaVotacao(String partido, int sim, int nao, int abstencao, int obstrucao, String orientacao,
                                   Double coesao) {}

    public record VotoIndividual(Comum.DeputadoRef deputado, String voto) {}

    public record VotacaoDetalhe(String id, LocalDate data, LocalDateTime registro, Comum.OrgaoRef orgao,
                                 Integer eventoId, String descricao, Boolean aprovada, Placar placar, boolean nominal,
                                 Comum.ProposicaoRef proposicao, List<Comum.ProposicaoRef> proposicoesAfetadas,
                                 List<Orientacao> orientacoes, List<PartidoNaVotacao> partidos,
                                 List<VotoIndividual> votos, List<VotoIndividual> dissidentes) {}

    // ---------------------------------------------------------------- proposições

    /** @param diasSemMovimentacao Desde a última tramitação. */
    public record Proposicao(int id, String titulo, String tipo, String ementa, LocalDateTime apresentacao,
                             String situacao, String orgaoAtual, LocalDateTime ultimaTramitacao,
                             Long diasSemMovimentacao, String primeiroAutor) {}

    public record Autor(String nome, Integer deputadoId, String tipo, boolean proponente) {}

    public record Tramitacao(int sequencia, LocalDateTime dataHora, String orgao, String tipo, String situacao,
                             String despacho) {}

    public record ProposicaoDetalhe(int id, String titulo, String siglaTipo, String tipo, int numero, int ano,
                                    String ementa, List<String> palavrasChave, LocalDateTime apresentacao,
                                    String situacao, Comum.OrgaoRef orgaoAtual, Comum.DeputadoRef relator,
                                    String regime, String despacho, LocalDateTime ultimaTramitacao,
                                    Long diasSemMovimentacao, String urlInteiroTeor, Comum.ProposicaoRef principal,
                                    int apensadas, List<Autor> autores, List<String> temas,
                                    List<Tramitacao> tramitacoes, List<Comum.VotacaoRef> votacoes) {}

    // ---------------------------------------------------------------- partidos

    /**
     * @param coesaoMedia        Média do índice de Rice nas votações nominais do Plenário (0 a 1).
     * @param alinhamentoGoverno Orientações iguais às do Governo ÷ votações em que ambos orientaram Sim/Não.
     */
    public record Partido(int id, String sigla, String nome, int bancada, Double coesaoMedia,
                          Comum.Indicador alinhamentoGoverno, BigDecimal gastoTotal, BigDecimal gastoMedioPorDeputado) {}

    public record Membro(Comum.DeputadoRef deputado, String situacao) {}

    public record Migracao(Comum.DeputadoRef deputado, String outroPartido, LocalDate data) {}

    public record BancadaMes(LocalDate mes, int deputados) {}

    public record PartidoDetalhe(Partido partido, Integer numeroEleitoral, String urlLogo, int legislatura,
                                 List<Membro> membros, List<Migracao> entradas, List<Migracao> saidas,
                                 List<BancadaMes> bancadaNoTempo) {}

    // ---------------------------------------------------------------- órgãos e agenda

    public record Orgao(int id, String sigla, String nome, String tipo, String situacao, int membrosAtuais) {}

    public record MembroOrgao(Comum.DeputadoRef deputado, String cargo, LocalDate desde) {}

    public record ProposicaoParada(Comum.ProposicaoRef proposicao, LocalDateTime desde, long dias) {}

    public record OrgaoDetalhe(int id, String sigla, String nome, String apelido, String tipo, String situacao,
                               String casa, String sala, int ano, List<MembroOrgao> membros, int reunioesRealizadas,
                               int reunioesCanceladas, Double presencaMedia, int proposicoesAguardando,
                               List<ProposicaoParada> maisTempoParadas) {}

    public record Evento(int id, LocalDateTime inicio, LocalDateTime fim, String tipo, String situacao,
                         String descricao, String local, List<String> orgaos, String urlPauta) {}

    // ---------------------------------------------------------------- frentes

    public record Frente(int id, String titulo, int legislatura, String coordenador, int membros) {}

    public record MembroFrente(Comum.DeputadoRef deputado, String cargo) {}

    public record ContagemPartido(String partido, int membros) {}

    public record FrenteDetalhe(int id, String titulo, int legislatura, LocalDate criacao, String telefone,
                                String situacao, String urlDocumento, Comum.DeputadoRef coordenador,
                                List<MembroFrente> membros, List<ContagemPartido> porPartido) {}

    // ---------------------------------------------------------------- análises

    public record Ponto(Comum.DeputadoRef deputado, double x, double y, int votacoes) {}

    /** @param varianciaExplicada Quanto das diferenças de voto o plano consegue mostrar (0 a 1). */
    public record MapaProximidade(int legislatura, int votacoes, int deputados, double varianciaExplicada,
                                  List<Ponto> pontos) {}

    /** @param jaccard Membros em comum ÷ membros das duas frentes juntas (0 a 1). */
    public record Sobreposicao(Comum.FrenteRef frenteA, Comum.FrenteRef frenteB, double jaccard, int membrosEmComum) {}

    public record Gargalo(Comum.OrgaoRef orgao, int passagens, double medianaDias, double p90Dias, int paradasAgora) {}

    // ---------------------------------------------------------------- referências e situação

    public record Legislatura(int id, LocalDate inicio, LocalDate fim) {}

    public record Referencias(List<Legislatura> legislaturas, int legislaturaAtual, List<Comum.Item> ufs,
                              List<Comum.Item> partidos, List<Comum.Item> temas, List<Comum.Item> categoriasDespesa,
                              List<Comum.Item> tiposProposicao, List<Comum.Item> situacoesProposicao,
                              List<Comum.Item> tiposEvento, List<Comum.Item> comissoes) {}

    public record Busca(String texto, List<Comum.Item> deputados, List<Comum.Item> proposicoes,
                        List<Comum.Item> partidos, List<Comum.Item> orgaos, List<Comum.Item> frentes,
                        List<Comum.Item> fornecedores) {}

    public record UltimaCarga(String recurso, Integer ano, OffsetDateTime concluidaEm, Integer linhas) {}

    public record Totais(long deputados, long proposicoes, long votacoes, long votos, long despesas, long eventos) {}

    public record SituacaoDados(List<UltimaCarga> cargas, Totais totais) {}

    public record Carga(int id, String fonte, String recurso, String origem, String status, OffsetDateTime iniciadaEm,
                        OffsetDateTime concluidaEm, Integer linhasLidas, Integer linhasGravadas, String erro) {}
}
