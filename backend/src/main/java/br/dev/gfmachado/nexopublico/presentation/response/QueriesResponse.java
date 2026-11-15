package br.dev.gfmachado.nexopublico.presentation.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas de gastos, votações, proposições, partidos, órgãos, frentes, análises e referências. */
public final class QueriesResponse {

    private QueriesResponse() {}

    // ---------------------------------------------------------------- gastos

    public record MonthValue(int mes, BigDecimal total) {}

    public record Category(int id, String nome, BigDecimal total, int lancamentos) {}

    public record DeputySpending(Common.DeputyRef deputado, BigDecimal total, int lancamentos) {}

    public record PartySpending(String partido, BigDecimal total, int deputados, BigDecimal mediaPorDeputado) {}

    public record StateSpending(String uf, BigDecimal total, int deputados, BigDecimal mediaPorDeputado) {}

    /**
     * @param porDeputado Todos os deputados com gasto no filtro, do maior para o menor (maioresDeputados são os primeiros).
     * @param porUf       Total e média por deputado de cada UF (a UF do deputado na data de cada despesa).
     */
    public record SpendingOverview(int ano, Integer mes, BigDecimal total, long lancamentos, int deputados,
                                 BigDecimal mediaPorDeputado, List<MonthValue> serieMensal, List<Category> porCategoria,
                                 List<DeputySpending> maioresDeputados, List<PartySpending> porPartido,
                                 List<DeputySpending> porDeputado, List<StateSpending> porUf) {}

    public record Supplier(int id, String nome, String cnpjCpf, BigDecimal total, int lancamentos, int deputados) {}

    public record SupplierDetail(int id, String nome, String cnpjCpf, int ano, BigDecimal total, int lancamentos,
                                    List<DeputySpending> porDeputado, List<MonthValue> serieMensal,
                                    List<Category> porCategoria) {}

    // ---------------------------------------------------------------- votações

    public record VoteTally(Integer sim, Integer nao, Integer outros) {}

    /** @param resultado APROVADA, REJEITADA, TEXTO_MANTIDO ou TEXTO_SUPRIMIDO; null se a Câmara não informa. */
    public record VotingEvent(String id, LocalDate data, String orgao, String descricao, Common.LegislativeProposalRef proposicao,
                          Boolean aprovada, String resultado, VoteTally placar, boolean nominal) {}

    public record VotingGuidance(String bancada, String orientacao) {}

    /** @param coesao Índice de Rice (0 = dividida ao meio, 1 = unânime); null sem votos Sim/Não. */
    public record PartyInVotingEvent(String partido, int sim, int nao, int abstencao, int obstrucao, String orientacao,
                                   Double coesao) {}

    public record IndividualVote(Common.DeputyRef deputado, String voto) {}

    public record VotingEventDetail(String id, LocalDate data, LocalDateTime registro, Common.LegislativeBodyRef orgao,
                                 Integer eventoId, String descricao, Boolean aprovada, String resultado,
                                 VoteTally placar, boolean nominal,
                                 Common.LegislativeProposalRef proposicao, List<Common.LegislativeProposalRef> proposicoesAfetadas,
                                 List<VotingGuidance> orientacoes, List<PartyInVotingEvent> partidos,
                                 List<IndividualVote> votos, List<IndividualVote> dissidentes) {}

    // ---------------------------------------------------------------- proposições

    /** @param diasSemMovimentacao Desde a última tramitação. */
    public record LegislativeProposal(int id, String titulo, String tipo, String ementa, LocalDateTime apresentacao,
                             String situacao, String orgaoAtual, LocalDateTime ultimaTramitacao,
                             Long diasSemMovimentacao, String primeiroAutor) {}

    public record Author(String nome, Integer deputadoId, String tipo, boolean proponente) {}

    public record ProcessingStep(int sequencia, LocalDateTime dataHora, String orgao, String tipo, String situacao,
                             String despacho) {}

    public record LegislativeProposalDetail(int id, String titulo, String siglaTipo, String tipo, int numero, int ano,
                                    String ementa, List<String> palavrasChave, LocalDateTime apresentacao,
                                    String situacao, Common.LegislativeBodyRef orgaoAtual, Common.DeputyRef relator,
                                    String regime, String despacho, LocalDateTime ultimaTramitacao,
                                    Long diasSemMovimentacao, String urlInteiroTeor, Common.LegislativeProposalRef principal,
                                    int apensadas, List<Author> autores, List<String> temas,
                                    List<ProcessingStep> tramitacoes, List<Common.VotingEventRef> votacoes) {}

    // ---------------------------------------------------------------- partidos

    /**
     * @param coesaoMedia        Média do índice de Rice nas votações nominais do Plenário (0 a 1).
     * @param alinhamentoGoverno Orientações iguais às do Governo ÷ votações em que ambos orientaram Sim/Não.
     */
    public record Party(int id, String sigla, String nome, int bancada, Double coesaoMedia,
                          Common.Indicator alinhamentoGoverno, BigDecimal gastoTotal, BigDecimal gastoMedioPorDeputado) {}

    public record Member(Common.DeputyRef deputado, String situacao) {}

    public record Migration(Common.DeputyRef deputado, String outroPartido, LocalDate data) {}

    public record CaucusMonth(LocalDate mes, int deputados) {}

    public record PartyDetail(Party partido, Integer numeroEleitoral, String urlLogo, int legislatura,
                                 List<Member> membros, List<Migration> entradas, List<Migration> saidas,
                                 List<CaucusMonth> bancadaNoTempo) {}

    // ---------------------------------------------------------------- órgãos e agenda

    public record LegislativeBody(int id, String sigla, String nome, String tipo, String situacao, int membrosAtuais) {}

    public record BodyMembership(Common.DeputyRef deputado, String cargo, LocalDate desde) {}

    public record StalledProposal(Common.LegislativeProposalRef proposicao, LocalDateTime desde, long dias) {}

    public record LegislativeBodyDetail(int id, String sigla, String nome, String apelido, String tipo, String situacao,
                               String casa, String sala, int ano, List<BodyMembership> membros, int reunioesRealizadas,
                               int reunioesCanceladas, Double presencaMedia, int proposicoesAguardando,
                               List<StalledProposal> maisTempoParadas) {}

    public record LegislativeEvent(int id, LocalDateTime inicio, LocalDateTime fim, String tipo, String situacao,
                         String descricao, String local, List<String> orgaos, String urlPauta) {}

    // ---------------------------------------------------------------- frentes

    public record ParliamentaryFront(int id, String titulo, int legislatura, String coordenador, int membros) {}

    public record FrontMembership(Common.DeputyRef deputado, String cargo) {}

    public record PartyCount(String partido, int membros) {}

    public record ParliamentaryFrontDetail(int id, String titulo, int legislatura, LocalDate criacao, String telefone,
                                String situacao, String urlDocumento, Common.DeputyRef coordenador,
                                List<FrontMembership> membros, List<PartyCount> porPartido) {}

    // ---------------------------------------------------------------- análises

    /** @param grupos Group do deputado em cada agrupamento, na ordem de {@code agrupamentos}. */
    public record Point(Common.DeputyRef deputado, double x, double y, int votacoes, List<Integer> grupos) {}

    /**
     * @param varianciaExplicada Quanto das diferenças de voto o plano consegue mostrar (0 a 1).
     * @param varianciaX         Parte dela mostrada pelo eixo x; {@code varianciaY}, pelo eixo y.
     * @param silhuetas          Silhouette média de cada número de grupos testado (−1 a 1).
     * @param kSugerido          Número de grupos com maior silhueta entre os agrupamentos devolvidos.
     */
    public record ProximityMap(int legislatura, int votacoes, int deputados, double varianciaExplicada,
                                  double varianciaX, double varianciaY, List<Point> pontos,
                                  List<Clustering> agrupamentos, List<Silhouette> silhuetas, int kSugerido,
                                  List<PartyAgreement> partidos) {}

    public record Clustering(int k, double silhueta, List<Group> grupos) {}

    /**
     * @param concordancia Concordância média dos membros deste grupo com os de cada grupo, na ordem dos grupos;
     *                     a posição do próprio grupo é a concordância interna (null se não houver pares).
     */
    public record Group(int indice, int deputados, Common.DeputyRef medoide, List<Double> concordancia) {}

    public record Silhouette(int k, double valor) {}

    public record PartyAgreement(String partido, int deputados, Double concordanciaInterna) {}

    /**
     * @param jaccard  Membros em comum ÷ membros das duas frentes juntas (0 a 1).
     * @param membrosA Tamanho da frente A; {@code membrosB}, da frente B.
     */
    public record Overlap(Common.ParliamentaryFrontRef frenteA, Common.ParliamentaryFrontRef frenteB, double jaccard, int membrosEmComum,
                               int membrosA, int membrosB) {}

    /**
     * Laboratório de outliers da cota.
     *
     * @param avaliados  Lançamentos das categorias com amostra suficiente (30 ou mais).
     * @param histograma Faixas em escala logarítmica da categoria escolhida; vazio sem categoria.
     */
    public record OutlierLab(int ano, OutlierCriterion criterio, Integer categoria, int lancamentos, int avaliados,
                                      int acima, BigDecimal valorAcima, List<CategoryOutliers> categorias,
                                      List<HistogramBin> histograma) {}

    public record OutlierCriterion(String metodo, double parametro, String escala) {}

    /**
     * @param limite     Valor a partir do qual (exclusive) o lançamento é incomum na categoria; null se não avaliada.
     * @param observacao AMOSTRA_PEQUENA (menos de 30 lançamentos, não avaliada) ou MAD_ZERO_USOU_P90.
     */
    public record CategoryOutliers(int id, String nome, int lancamentos, BigDecimal minimo, BigDecimal q1,
                                    BigDecimal mediana, BigDecimal q3, BigDecimal maximo, BigDecimal mad,
                                    BigDecimal limite, int acima, BigDecimal valorAcima, String observacao) {}

    public record HistogramBin(BigDecimal inicio, BigDecimal fim, int total, int acima) {}

    /** @param vezesLimite Valor ÷ limite da categoria; {@code vezesMediana}, valor ÷ mediana. */
    public record UnusualEntry(Common.DeputyRef deputado, int categoriaId, String categoria, Integer fornecedorId,
                                    String fornecedor, String cnpjCpf, LocalDate data, String numDocumento,
                                    BigDecimal valor, BigDecimal limite, BigDecimal mediana, double vezesLimite,
                                    double vezesMediana, String urlDocumento) {}

    public record Bottleneck(Common.LegislativeBodyRef orgao, int passagens, double medianaDias, double p90Dias, int paradasAgora) {}

    // ---------------------------------------------------------------- referências e situação

    public record LegislativeTerm(int id, LocalDate inicio, LocalDate fim) {}

    public record References(List<LegislativeTerm> legislaturas, int legislaturaAtual, List<Common.Item> ufs,
                              List<Common.Item> partidos, List<Common.Item> temas, List<Common.Item> categoriasDespesa,
                              List<Common.Item> tiposProposicao, List<Common.Item> situacoesProposicao,
                              List<Common.Item> tiposEvento, List<Common.Item> comissoes) {}

    public record Search(String texto, List<Common.Item> deputados, List<Common.Item> proposicoes,
                        List<Common.Item> partidos, List<Common.Item> orgaos, List<Common.Item> frentes,
                        List<Common.Item> fornecedores) {}

    /**
     * @param cargaId Identificador da carga no NexoPúblico.
     * @param origem  URL do arquivo da Câmara que foi carregado (ou da API).
     * @param sha256  SHA-256 do arquivo carregado, para conferir uma cópia; null nas cargas pela API.
     */
    public record LatestDataLoad(String recurso, Integer ano, OffsetDateTime concluidaEm, Integer linhas, int cargaId,
                              String origem, String sha256) {}

    public record Totals(long deputados, long proposicoes, long votacoes, long votos, long despesas, long eventos) {}

    /** @param datas Data mais recentes da base: referência dos períodos padrão das consultas. */
    public record DataStatus(List<LatestDataLoad> cargas, Totals totais, DatabaseDates datas) {}

    public record DatabaseDates(LocalDate ultimaVotacao, LocalDate ultimoEvento, Integer anoDespesas, Integer anoTramitacoes) {}

    /**
     * @param visitas Navegadores distintos por dia; num período maior, a soma dos dias.
     * @param paginas Páginas servidas pelo servidor do site.
     */
    public record VisitsPeriod(LocalDate inicio, long visitas, long paginas) {}

    /**
     * @param desde   Primeiro dia com contagem.
     * @param origens Origin das visitas e acessos a arquivos dos últimos 30 dias.
     */
    /** @param total Null com menos de 5 contas: nada é publicado. */
    public record PublicStats(Long total, List<PublicGroup> porUf, List<PublicGroup> porFaixa, List<PublicGroup> porPerfil,
                          List<PublicUsage> uso) {}

    /**
     * Contas que usam uma funcionalidade, com os mesmos recortes e o mesmo limiar.
     *
     * @param acao   ALERTAS (recebem alertas por e-mail), RELATORIOS (têm relatório com IA salvo) ou CHAVES (têm chave de
     *               API ativa).
     * @param contas Null com menos contas que o limiar: nada é publicado.
     */
    public record PublicUsage(String acao, Long contas, List<PublicGroup> porUf, List<PublicGroup> porFaixa, List<PublicGroup> porPerfil) {}

    public record PublicGroup(String grupo, long contas) {}

    public record Visits(VisitsPeriod hoje, VisitsPeriod semana, VisitsPeriod mes, VisitsPeriod ano,
                          VisitsPeriod total, LocalDate desde, VisitOrigins origens) {}

    /**
     * @param minimoPorOrigem Origens com menos visitas no período aparecem somadas em "*" (outras).
     * @param visitas         Por tipo ('pagina' ou 'incorporado') e origem (host do Referer da primeira página
     *                        do dia; "" = direta ou desconhecida; "*" = outras).
     * @param arquivos        Requisições por tipo ('imagem', 'sitemap', 'feed', 'download') e detalhe.
     */
    public record VisitOrigins(LocalDate inicio, LocalDate fim, int minimoPorOrigem, List<VisitOrigin> visitas,
                                 List<FileAccess> arquivos) {}

    public record VisitOrigin(String tipo, String origem, long visitas) {}

    public record FileAccess(String tipo, String detalhe, long requisicoes) {}

    /**
     * @param dadosAtualizadosEm Última carga concluída: até quando vão os dados exibidos.
     * @param recusas            Arquivos cuja última carga foi recusada; os dados deles param em {@code ultimaBoaEm}.
     * @param avisos             Arquivos cuja última carga registrou mudança de cabeçalho, sem impedir a carga.
     */
    public record SourceStatus(TargetState api, TargetState arquivos, OffsetDateTime dadosAtualizadosEm,
                                List<PendingItem> recusas, List<PendingItem> avisos) {}

    /**
     * @param estado      ONLINE, LENTA, INSTAVEL, FORA ou SEM_DADOS (nenhuma verificação recente).
     * @param desde       Início da situação atual.
     * @param respondeuEm Última resposta no formato esperado.
     * @param publicadoEm Quando a Câmara publicou os arquivos em massa pela última vez (só em {@code arquivos}).
     */
    public record TargetState(String estado, OffsetDateTime desde, OffsetDateTime verificadoEm, Integer latenciaMs,
                             String detalhe, OffsetDateTime respondeuEm, OffsetDateTime publicadoEm) {}

    /** @param motivo FORMATO ou SANIDADE nas recusas; null nos avisos. */
    public record PendingItem(String recurso, Integer ano, OffsetDateTime quando, String motivo, String mensagem,
                            OffsetDateTime ultimaBoaEm) {}

    public record DataLoad(int id, String fonte, String recurso, String origem, String status, OffsetDateTime iniciadaEm,
                        OffsetDateTime concluidaEm, Integer linhasLidas, Integer linhasGravadas, String erro) {}
}
