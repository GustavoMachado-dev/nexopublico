package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/** Respostas de gastos, votações, proposições, partidos, órgãos, frentes, análises e referências. */
public final class QueriesResponse {

    private QueriesResponse() {}

    // ---------------------------------------------------------------- gastos

    public record MonthValue(@JsonProperty("mes") int month, BigDecimal total) {}

    public record Category(int id, @JsonProperty("nome") String name, BigDecimal total, @JsonProperty("lancamentos") int entries) {}

    public record DeputySpending(@JsonProperty("deputado") Common.DeputyRef deputy, BigDecimal total, @JsonProperty("lancamentos") int entries) {}

    public record PartySpending(@JsonProperty("partido") String party, BigDecimal total, @JsonProperty("deputados") int deputies, @JsonProperty("mediaPorDeputado") BigDecimal averagePerDeputy) {}

    public record StateSpending(@JsonProperty("uf") String stateCode, BigDecimal total, @JsonProperty("deputados") int deputies, @JsonProperty("mediaPorDeputado") BigDecimal averagePerDeputy) {}

    /**
     * @param byDeputy Todos os deputados com gasto no filtro, do maior para o menor (maioresDeputados são os primeiros).
     * @param byState       Total e média por deputado de cada UF (a UF do deputado na data de cada despesa).
     */
    public record SpendingOverview(@JsonProperty("ano") int year, @JsonProperty("mes") Integer month, BigDecimal total, @JsonProperty("lancamentos") long entries, @JsonProperty("deputados") int deputies,
                                 @JsonProperty("mediaPorDeputado") BigDecimal averagePerDeputy, @JsonProperty("serieMensal") List<MonthValue> monthlySeries, @JsonProperty("porCategoria") List<Category> byCategory,
                                 @JsonProperty("maioresDeputados") List<DeputySpending> topDeputies, @JsonProperty("porPartido") List<PartySpending> byParty,
                                 @JsonProperty("porDeputado") List<DeputySpending> byDeputy, @JsonProperty("porUf") List<StateSpending> byState) {}

    public record Supplier(int id, @JsonProperty("nome") String name, String cnpjCpf, BigDecimal total, @JsonProperty("lancamentos") int entries, @JsonProperty("deputados") int deputies) {}

    public record SupplierDetail(int id, @JsonProperty("nome") String name, String cnpjCpf, @JsonProperty("ano") int year, BigDecimal total, @JsonProperty("lancamentos") int entries,
                                    @JsonProperty("porDeputado") List<DeputySpending> byDeputy, @JsonProperty("serieMensal") List<MonthValue> monthlySeries,
                                    @JsonProperty("porCategoria") List<Category> byCategory) {}

    // ---------------------------------------------------------------- votações

    public record VoteTally(@JsonProperty("sim") Integer yes, @JsonProperty("nao") Integer no, @JsonProperty("outros") Integer others) {}

    /** @param result APROVADA, REJEITADA, TEXTO_MANTIDO ou TEXTO_SUPRIMIDO; null se a Câmara não informa. */
    public record VotingEvent(String id, @JsonProperty("data") LocalDate date, @JsonProperty("orgao") String body, @JsonProperty("descricao") String description, @JsonProperty("proposicao") Common.LegislativeProposalRef proposal,
                          @JsonProperty("aprovada") Boolean approved, @JsonProperty("resultado") String result, @JsonProperty("placar") VoteTally score, boolean nominal) {}

    public record VotingGuidance(@JsonProperty("bancada") String caucus, @JsonProperty("orientacao") String guidance) {}

    /** @param cohesion Índice de Rice (0 = dividida ao meio, 1 = unânime); null sem votos Sim/Não. */
    public record PartyInVotingEvent(@JsonProperty("partido") String party, @JsonProperty("sim") int yes, @JsonProperty("nao") int no, @JsonProperty("abstencao") int abstention, @JsonProperty("obstrucao") int obstruction, @JsonProperty("orientacao") String guidance,
                                   @JsonProperty("coesao") Double cohesion) {}

    public record IndividualVote(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("voto") String vote) {}

    public record VotingEventDetail(String id, @JsonProperty("data") LocalDate date, @JsonProperty("registro") LocalDateTime registryEntry, @JsonProperty("orgao") Common.LegislativeBodyRef body,
                                 @JsonProperty("eventoId") Integer eventId, @JsonProperty("descricao") String description, @JsonProperty("aprovada") Boolean approved, @JsonProperty("resultado") String result,
                                 @JsonProperty("placar") VoteTally score, boolean nominal,
                                 @JsonProperty("proposicao") Common.LegislativeProposalRef proposal, @JsonProperty("proposicoesAfetadas") List<Common.LegislativeProposalRef> affectedProposals,
                                 @JsonProperty("orientacoes") List<VotingGuidance> guidances, @JsonProperty("partidos") List<PartyInVotingEvent> parties,
                                 @JsonProperty("votos") List<IndividualVote> votes, @JsonProperty("dissidentes") List<IndividualVote> dissenters) {}

    // ---------------------------------------------------------------- proposições

    /** @param daysWithoutActivity Desde a última tramitação. */
    public record LegislativeProposal(int id, @JsonProperty("titulo") String title, @JsonProperty("tipo") String kind, @JsonProperty("ementa") String synopsis, @JsonProperty("apresentacao") LocalDateTime submission,
                             @JsonProperty("situacao") String situation, @JsonProperty("orgaoAtual") String currentBody, @JsonProperty("ultimaTramitacao") LocalDateTime lastProceeding,
                             @JsonProperty("diasSemMovimentacao") Long daysWithoutActivity, @JsonProperty("primeiroAutor") String firstAuthor) {}

    public record Author(@JsonProperty("nome") String name, @JsonProperty("deputadoId") Integer deputyId, @JsonProperty("tipo") String kind, @JsonProperty("proponente") boolean proponent) {}

    public record ProcessingStep(@JsonProperty("sequencia") int sequence, @JsonProperty("dataHora") LocalDateTime dateTime, @JsonProperty("orgao") String body, @JsonProperty("tipo") String kind, @JsonProperty("situacao") String situation,
                             @JsonProperty("despacho") String dispatch) {}

    public record LegislativeProposalDetail(int id, @JsonProperty("titulo") String title, @JsonProperty("siglaTipo") String kindAcronym, @JsonProperty("tipo") String kind, @JsonProperty("numero") int number, @JsonProperty("ano") int year,
                                    @JsonProperty("ementa") String synopsis, @JsonProperty("palavrasChave") List<String> keyPhrases, @JsonProperty("apresentacao") LocalDateTime submission,
                                    @JsonProperty("situacao") String situation, @JsonProperty("orgaoAtual") Common.LegislativeBodyRef currentBody, @JsonProperty("relator") Common.DeputyRef rapporteur,
                                    String regime, @JsonProperty("despacho") String dispatch, @JsonProperty("ultimaTramitacao") LocalDateTime lastProceeding,
                                    @JsonProperty("diasSemMovimentacao") Long daysWithoutActivity, @JsonProperty("urlInteiroTeor") String fullTextUrl, Common.LegislativeProposalRef principal,
                                    @JsonProperty("apensadas") int attached, @JsonProperty("autores") List<Author> authors, @JsonProperty("temas") List<String> themes,
                                    @JsonProperty("tramitacoes") List<ProcessingStep> proceedings, @JsonProperty("votacoes") List<Common.VotingEventRef> votingEvents) {}

    // ---------------------------------------------------------------- partidos

    /**
     * @param averageCohesion        Média do índice de Rice nas votações nominais do Plenário (0 a 1).
     * @param governmentAlignment Orientações iguais às do Governo ÷ votações em que ambos orientaram Sim/Não.
     */
    public record Party(int id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name, @JsonProperty("bancada") int caucus, @JsonProperty("coesaoMedia") Double averageCohesion,
                          @JsonProperty("alinhamentoGoverno") Common.Indicator governmentAlignment, @JsonProperty("gastoTotal") BigDecimal totalSpending, @JsonProperty("gastoMedioPorDeputado") BigDecimal averageSpendingPerDeputy) {}

    public record Member(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("situacao") String situation) {}

    public record Migration(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("outroPartido") String otherParty, @JsonProperty("data") LocalDate date) {}

    public record CaucusMonth(@JsonProperty("mes") LocalDate month, @JsonProperty("deputados") int deputies) {}

    public record PartyDetail(@JsonProperty("partido") Party party, @JsonProperty("numeroEleitoral") Integer electoralNumber, @JsonProperty("urlLogo") String logoUrl, @JsonProperty("legislatura") int term,
                                 @JsonProperty("membros") List<Member> members, @JsonProperty("entradas") List<Migration> arrivals, @JsonProperty("saidas") List<Migration> departures,
                                 @JsonProperty("bancadaNoTempo") List<CaucusMonth> caucusOverTime) {}

    // ---------------------------------------------------------------- órgãos e agenda

    public record LegislativeBody(int id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name, @JsonProperty("tipo") String kind, @JsonProperty("situacao") String situation, @JsonProperty("membrosAtuais") int currentMembers) {}

    public record BodyMembership(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("cargo") String role, @JsonProperty("desde") LocalDate since) {}

    public record StalledProposal(@JsonProperty("proposicao") Common.LegislativeProposalRef proposal, @JsonProperty("desde") LocalDateTime since, @JsonProperty("dias") long days) {}

    public record LegislativeBodyDetail(int id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name, @JsonProperty("apelido") String nickname, @JsonProperty("tipo") String kind, @JsonProperty("situacao") String situation,
                               @JsonProperty("casa") String house, @JsonProperty("sala") String room, @JsonProperty("ano") int year, @JsonProperty("membros") List<BodyMembership> members, @JsonProperty("reunioesRealizadas") int heldMeetings,
                               @JsonProperty("reunioesCanceladas") int canceledMeetings, @JsonProperty("presencaMedia") Double averageAttendance, @JsonProperty("proposicoesAguardando") int waitingProposals,
                               @JsonProperty("maisTempoParadas") List<StalledProposal> longestStalled) {}

    public record LegislativeEvent(int id, @JsonProperty("inicio") LocalDateTime start, @JsonProperty("fim") LocalDateTime end, @JsonProperty("tipo") String kind, @JsonProperty("situacao") String situation,
                         @JsonProperty("descricao") String description, String local, @JsonProperty("orgaos") List<String> bodies, @JsonProperty("urlPauta") String agendaUrl) {}

    // ---------------------------------------------------------------- frentes

    public record ParliamentaryFront(int id, @JsonProperty("titulo") String title, @JsonProperty("legislatura") int term, @JsonProperty("coordenador") String coordinator, @JsonProperty("membros") int members) {}

    public record FrontMembership(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("cargo") String role) {}

    public record PartyCount(@JsonProperty("partido") String party, @JsonProperty("membros") int members) {}

    public record ParliamentaryFrontDetail(int id, @JsonProperty("titulo") String title, @JsonProperty("legislatura") int term, @JsonProperty("criacao") LocalDate creation, @JsonProperty("telefone") String phone,
                                @JsonProperty("situacao") String situation, @JsonProperty("urlDocumento") String documentUrl, @JsonProperty("coordenador") Common.DeputyRef coordinator,
                                @JsonProperty("membros") List<FrontMembership> members, @JsonProperty("porPartido") List<PartyCount> byParty) {}

    // ---------------------------------------------------------------- análises

    /** @param groups Group do deputado em cada agrupamento, na ordem de {@code agrupamentos}. */
    public record Point(@JsonProperty("deputado") Common.DeputyRef deputy, double x, double y, @JsonProperty("votacoes") int votingEvents, @JsonProperty("grupos") List<Integer> groups) {}

    /**
     * @param explainedVariance Quanto das diferenças de voto o plano consegue mostrar (0 a 1).
     * @param varianceX         Parte dela mostrada pelo eixo x; {@code varianciaY}, pelo eixo y.
     * @param silhouettes          Silhouette média de cada número de grupos testado (−1 a 1).
     * @param suggestedK          Número de grupos com maior silhueta entre os agrupamentos devolvidos.
     */
    public record ProximityMap(@JsonProperty("legislatura") int term, @JsonProperty("votacoes") int votingEvents, @JsonProperty("deputados") int deputies, @JsonProperty("varianciaExplicada") double explainedVariance,
                                  @JsonProperty("varianciaX") double varianceX, @JsonProperty("varianciaY") double varianceY, @JsonProperty("pontos") List<Point> points,
                                  @JsonProperty("agrupamentos") List<Clustering> groupings, @JsonProperty("silhuetas") List<Silhouette> silhouettes, @JsonProperty("kSugerido") int suggestedK,
                                  @JsonProperty("partidos") List<PartyAgreement> parties) {}

    public record Clustering(int k, @JsonProperty("silhueta") double silhouette, @JsonProperty("grupos") List<Group> groups) {}

    /**
     * @param agreement Concordância média dos membros deste grupo com os de cada grupo, na ordem dos grupos;
     *                     a posição do próprio grupo é a concordância interna (null se não houver pares).
     */
    public record Group(@JsonProperty("indice") int index, @JsonProperty("deputados") int deputies, @JsonProperty("medoide") Common.DeputyRef medoid, @JsonProperty("concordancia") List<Double> agreement) {}

    public record Silhouette(int k, @JsonProperty("valor") double value) {}

    public record PartyAgreement(@JsonProperty("partido") String party, @JsonProperty("deputados") int deputies, @JsonProperty("concordanciaInterna") Double internalAgreement) {}

    /**
     * @param jaccard  Membros em comum ÷ membros das duas frentes juntas (0 a 1).
     * @param membersA Tamanho da frente A; {@code membrosB}, da frente B.
     */
    public record Overlap(@JsonProperty("frenteA") Common.ParliamentaryFrontRef frontA, @JsonProperty("frenteB") Common.ParliamentaryFrontRef frontB, double jaccard, @JsonProperty("membrosEmComum") int membersInCommon,
                               @JsonProperty("membrosA") int membersA, @JsonProperty("membrosB") int membersB) {}

    /**
     * Laboratório de outliers da cota.
     *
     * @param evaluatedCount  Lançamentos das categorias com amostra suficiente (30 ou mais).
     * @param histogram Faixas em escala logarítmica da categoria escolhida; vazio sem categoria.
     */
    public record OutlierLab(@JsonProperty("ano") int year, @JsonProperty("criterio") OutlierCriterion criterion, @JsonProperty("categoria") Integer category, @JsonProperty("lancamentos") int entries, @JsonProperty("avaliados") int evaluatedCount,
                                      @JsonProperty("acima") int above, @JsonProperty("valorAcima") BigDecimal valueAbove, @JsonProperty("categorias") List<CategoryOutliers> categories,
                                      @JsonProperty("histograma") List<HistogramBin> histogram) {}

    public record OutlierCriterion(@JsonProperty("metodo") String method, @JsonProperty("parametro") double parameter, @JsonProperty("escala") String scale) {}

    /**
     * @param limit     Valor a partir do qual (exclusive) o lançamento é incomum na categoria; null se não avaliada.
     * @param note AMOSTRA_PEQUENA (menos de 30 lançamentos, não avaliada) ou MAD_ZERO_USOU_P90.
     */
    public record CategoryOutliers(int id, @JsonProperty("nome") String name, @JsonProperty("lancamentos") int entries, @JsonProperty("minimo") BigDecimal min, BigDecimal q1,
                                    @JsonProperty("mediana") BigDecimal median, BigDecimal q3, @JsonProperty("maximo") BigDecimal max, BigDecimal mad,
                                    @JsonProperty("limite") BigDecimal limit, @JsonProperty("acima") int above, @JsonProperty("valorAcima") BigDecimal valueAbove, @JsonProperty("observacao") String note) {}

    public record HistogramBin(@JsonProperty("inicio") BigDecimal start, @JsonProperty("fim") BigDecimal end, int total, @JsonProperty("acima") int above) {}

    /** @param timesLimit Valor ÷ limite da categoria; {@code vezesMediana}, valor ÷ mediana. */
    public record UnusualEntry(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("categoriaId") int categoryId, @JsonProperty("categoria") String category, @JsonProperty("fornecedorId") Integer supplierId,
                                    @JsonProperty("fornecedor") String supplier, String cnpjCpf, @JsonProperty("data") LocalDate date, String numDocumento,
                                    @JsonProperty("valor") BigDecimal value, @JsonProperty("limite") BigDecimal limit, @JsonProperty("mediana") BigDecimal median, @JsonProperty("vezesLimite") double timesLimit,
                                    @JsonProperty("vezesMediana") double timesMedian, @JsonProperty("urlDocumento") String documentUrl) {}

    public record Bottleneck(@JsonProperty("orgao") Common.LegislativeBodyRef body, @JsonProperty("passagens") int passages, @JsonProperty("medianaDias") double medianDays, @JsonProperty("p90Dias") double p90Days, @JsonProperty("paradasAgora") int stalledNow) {}

    // ---------------------------------------------------------------- referências e situação

    public record LegislativeTerm(int id, @JsonProperty("inicio") LocalDate start, @JsonProperty("fim") LocalDate end) {}

    public record References(@JsonProperty("legislaturas") List<LegislativeTerm> terms, @JsonProperty("legislaturaAtual") int currentTerm, @JsonProperty("ufs") List<Common.Item> states,
                              @JsonProperty("partidos") List<Common.Item> parties, @JsonProperty("temas") List<Common.Item> themes, @JsonProperty("categoriasDespesa") List<Common.Item> expenseCategories,
                              @JsonProperty("tiposProposicao") List<Common.Item> proposalKinds, @JsonProperty("situacoesProposicao") List<Common.Item> proposalSituations,
                              @JsonProperty("tiposEvento") List<Common.Item> eventKinds, @JsonProperty("comissoes") List<Common.Item> committees) {}

    public record Search(@JsonProperty("texto") String text, @JsonProperty("deputados") List<Common.Item> deputies, @JsonProperty("proposicoes") List<Common.Item> proposals,
                        @JsonProperty("partidos") List<Common.Item> parties, @JsonProperty("orgaos") List<Common.Item> bodies, @JsonProperty("frentes") List<Common.Item> fronts,
                        @JsonProperty("fornecedores") List<Common.Item> suppliers) {}

    /**
     * @param loadId Identificador da carga no NexoPúblico.
     * @param origin  URL do arquivo da Câmara que foi carregado (ou da API).
     * @param sha256  SHA-256 do arquivo carregado, para conferir uma cópia; null nas cargas pela API.
     */
    public record LatestDataLoad(@JsonProperty("recurso") String resource, @JsonProperty("ano") Integer year, @JsonProperty("concluidaEm") OffsetDateTime completedAt, @JsonProperty("linhas") Integer rows, @JsonProperty("cargaId") int loadId,
                              @JsonProperty("origem") String origin, String sha256) {}

    public record Totals(@JsonProperty("deputados") long deputies, @JsonProperty("proposicoes") long proposals, @JsonProperty("votacoes") long votingEvents, @JsonProperty("votos") long votes, @JsonProperty("despesas") long expenses, @JsonProperty("eventos") long events) {}

    /** @param dates Data mais recentes da base: referência dos períodos padrão das consultas. */
    public record DataStatus(@JsonProperty("cargas") List<LatestDataLoad> loads, @JsonProperty("totais") Totals totals, @JsonProperty("datas") DatabaseDates dates) {}

    public record DatabaseDates(@JsonProperty("ultimaVotacao") LocalDate lastVotingEvent, @JsonProperty("ultimoEvento") LocalDate lastEvent, @JsonProperty("anoDespesas") Integer expensesYear, @JsonProperty("anoTramitacoes") Integer proceedingsYear) {}

    /**
     * @param visits Navegadores distintos por dia; num período maior, a soma dos dias.
     * @param pages Páginas servidas pelo servidor do site.
     */
    public record VisitsPeriod(@JsonProperty("inicio") LocalDate start, @JsonProperty("visitas") long visits, @JsonProperty("paginas") long pages) {}

    /**
     * @param since   Primeiro dia com contagem.
     * @param origins Origin das visitas e acessos a arquivos dos últimos 30 dias.
     */
    /** @param total Null com menos de 5 contas: nada é publicado. */
    public record PublicStats(Long total, @JsonProperty("porUf") List<PublicGroup> byState, @JsonProperty("porFaixa") List<PublicGroup> byBin, @JsonProperty("porPerfil") List<PublicGroup> byProfile,
                          @JsonProperty("uso") List<PublicUsage> usage) {}

    /**
     * Contas que usam uma funcionalidade, com os mesmos recortes e o mesmo limiar.
     *
     * @param action   ALERTAS (recebem alertas por e-mail), RELATORIOS (têm relatório com IA salvo) ou CHAVES (têm chave de
     *               API ativa).
     * @param accounts Null com menos contas que o limiar: nada é publicado.
     */
    public record PublicUsage(@JsonProperty("acao") String action, @JsonProperty("contas") Long accounts, @JsonProperty("porUf") List<PublicGroup> byState, @JsonProperty("porFaixa") List<PublicGroup> byBin, @JsonProperty("porPerfil") List<PublicGroup> byProfile) {}

    public record PublicGroup(@JsonProperty("grupo") String group, @JsonProperty("contas") long accounts) {}

    public record Visits(@JsonProperty("hoje") VisitsPeriod today, @JsonProperty("semana") VisitsPeriod week, @JsonProperty("mes") VisitsPeriod month, @JsonProperty("ano") VisitsPeriod year,
                          VisitsPeriod total, @JsonProperty("desde") LocalDate since, @JsonProperty("origens") VisitOrigins origins) {}

    /**
     * @param minPerOrigin Origens com menos visitas no período aparecem somadas em "*" (outras).
     * @param visits         Por tipo ('pagina' ou 'incorporado') e origem (host do Referer da primeira página
     *                        do dia; "" = direta ou desconhecida; "*" = outras).
     * @param files        Requisições por tipo ('imagem', 'sitemap', 'feed', 'download') e detalhe.
     */
    public record VisitOrigins(@JsonProperty("inicio") LocalDate start, @JsonProperty("fim") LocalDate end, @JsonProperty("minimoPorOrigem") int minPerOrigin, @JsonProperty("visitas") List<VisitOrigin> visits,
                                 @JsonProperty("arquivos") List<FileAccess> files) {}

    public record VisitOrigin(@JsonProperty("tipo") String kind, @JsonProperty("origem") String origin, @JsonProperty("visitas") long visits) {}

    public record FileAccess(@JsonProperty("tipo") String kind, @JsonProperty("detalhe") String detail, @JsonProperty("requisicoes") long requestCount) {}

    /**
     * @param dataUpdatedAt Última carga concluída: até quando vão os dados exibidos.
     * @param rejections            Arquivos cuja última carga foi recusada; os dados deles param em {@code ultimaBoaEm}.
     * @param warnings             Arquivos cuja última carga registrou mudança de cabeçalho, sem impedir a carga.
     */
    public record SourceStatus(TargetState api, @JsonProperty("arquivos") TargetState files, @JsonProperty("dadosAtualizadosEm") OffsetDateTime dataUpdatedAt,
                                @JsonProperty("recusas") List<PendingItem> rejections, @JsonProperty("avisos") List<PendingItem> warnings) {}

    /**
     * @param state      ONLINE, LENTA, INSTAVEL, FORA ou SEM_DADOS (nenhuma verificação recente).
     * @param since       Início da situação atual.
     * @param respondedAt Última resposta no formato esperado.
     * @param publishedAt Quando a Câmara publicou os arquivos em massa pela última vez (só em {@code arquivos}).
     */
    public record TargetState(@JsonProperty("estado") String state, @JsonProperty("desde") OffsetDateTime since, @JsonProperty("verificadoEm") OffsetDateTime checkedAt, @JsonProperty("latenciaMs") Integer latencyMs,
                             @JsonProperty("detalhe") String detail, @JsonProperty("respondeuEm") OffsetDateTime respondedAt, @JsonProperty("publicadoEm") OffsetDateTime publishedAt) {}

    /** @param reason FORMATO ou SANIDADE nas recusas; null nos avisos. */
    public record PendingItem(@JsonProperty("recurso") String resource, @JsonProperty("ano") Integer year, @JsonProperty("quando") OffsetDateTime when, @JsonProperty("motivo") String reason, @JsonProperty("mensagem") String message,
                            @JsonProperty("ultimaBoaEm") OffsetDateTime lastGoodAt) {}

    public record DataLoad(int id, @JsonProperty("fonte") String source, @JsonProperty("recurso") String resource, @JsonProperty("origem") String origin, String status, @JsonProperty("iniciadaEm") OffsetDateTime startedAt,
                        @JsonProperty("concluidaEm") OffsetDateTime completedAt, @JsonProperty("linhasLidas") Integer rowsRead, @JsonProperty("linhasGravadas") Integer rowsWritten, @JsonProperty("erro") String error) {}
}
