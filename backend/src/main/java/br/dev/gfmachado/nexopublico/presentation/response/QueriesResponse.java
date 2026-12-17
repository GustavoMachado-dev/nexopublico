package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Responses for spending, voting events, legislative proposals, parties, legislative bodies, parliamentary fronts,
 * analyses and references.
 */
public final class QueriesResponse {

    private QueriesResponse() {}

    // ---------------------------------------------------------------- spending

    public record MonthValue(@JsonProperty("mes") int month, BigDecimal total) {}

    public record Category(int id, @JsonProperty("nome") String name, BigDecimal total, @JsonProperty("lancamentos") int entries) {}

    public record DeputySpending(@JsonProperty("deputado") Common.DeputyRef deputy, BigDecimal total, @JsonProperty("lancamentos") int entries) {}

    public record PartySpending(@JsonProperty("partido") String party, BigDecimal total, @JsonProperty("deputados") int deputies, @JsonProperty("mediaPorDeputado") BigDecimal averagePerDeputy) {}

    public record StateSpending(@JsonProperty("uf") String stateCode, BigDecimal total, @JsonProperty("deputados") int deputies, @JsonProperty("mediaPorDeputado") BigDecimal averagePerDeputy) {}

    /**
     * @param byDeputy All deputies with spending in the filter, from highest to lowest ({@code maioresDeputados}
     *                 are the first ones).
     * @param byState  Total and average per deputy for each state (the deputy's state on the date of each expense).
     */
    public record SpendingOverview(@JsonProperty("ano") int year, @JsonProperty("mes") Integer month, BigDecimal total, @JsonProperty("lancamentos") long entries, @JsonProperty("deputados") int deputies,
                                 @JsonProperty("mediaPorDeputado") BigDecimal averagePerDeputy, @JsonProperty("serieMensal") List<MonthValue> monthlySeries, @JsonProperty("porCategoria") List<Category> byCategory,
                                 @JsonProperty("maioresDeputados") List<DeputySpending> topDeputies, @JsonProperty("porPartido") List<PartySpending> byParty,
                                 @JsonProperty("porDeputado") List<DeputySpending> byDeputy, @JsonProperty("porUf") List<StateSpending> byState) {}

    public record Supplier(int id, @JsonProperty("nome") String name, String cnpjCpf, BigDecimal total, @JsonProperty("lancamentos") int entries, @JsonProperty("deputados") int deputies) {}

    public record SupplierDetail(int id, @JsonProperty("nome") String name, String cnpjCpf, @JsonProperty("ano") int year, BigDecimal total, @JsonProperty("lancamentos") int entries,
                                    @JsonProperty("porDeputado") List<DeputySpending> byDeputy, @JsonProperty("serieMensal") List<MonthValue> monthlySeries,
                                    @JsonProperty("porCategoria") List<Category> byCategory) {}

    // ---------------------------------------------------------------- voting events

    public record VoteTally(@JsonProperty("sim") Integer yes, @JsonProperty("nao") Integer no, @JsonProperty("outros") Integer others) {}

    /** @param result APROVADA, REJEITADA, TEXTO_MANTIDO or TEXTO_SUPRIMIDO; null if the Chamber does not report it. */
    public record VotingEvent(String id, @JsonProperty("data") LocalDate date, @JsonProperty("orgao") String body, @JsonProperty("descricao") String description, @JsonProperty("proposicao") Common.LegislativeProposalRef proposal,
                          @JsonProperty("aprovada") Boolean approved, @JsonProperty("resultado") String result, @JsonProperty("placar") VoteTally score, boolean nominal) {}

    public record VotingGuidance(@JsonProperty("bancada") String caucus, @JsonProperty("orientacao") String guidance) {}

    /** @param cohesion Rice index (0 = split in half, 1 = unanimous); null without Sim/Não votes. */
    public record PartyInVotingEvent(@JsonProperty("partido") String party, @JsonProperty("sim") int yes, @JsonProperty("nao") int no, @JsonProperty("abstencao") int abstention, @JsonProperty("obstrucao") int obstruction, @JsonProperty("orientacao") String guidance,
                                   @JsonProperty("coesao") Double cohesion) {}

    public record IndividualVote(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("voto") String vote) {}

    public record VotingEventDetail(String id, @JsonProperty("data") LocalDate date, @JsonProperty("registro") LocalDateTime registryEntry, @JsonProperty("orgao") Common.LegislativeBodyRef body,
                                 @JsonProperty("eventoId") Integer eventId, @JsonProperty("descricao") String description, @JsonProperty("aprovada") Boolean approved, @JsonProperty("resultado") String result,
                                 @JsonProperty("placar") VoteTally score, boolean nominal,
                                 @JsonProperty("proposicao") Common.LegislativeProposalRef proposal, @JsonProperty("proposicoesAfetadas") List<Common.LegislativeProposalRef> affectedProposals,
                                 @JsonProperty("orientacoes") List<VotingGuidance> guidances, @JsonProperty("partidos") List<PartyInVotingEvent> parties,
                                 @JsonProperty("votos") List<IndividualVote> votes, @JsonProperty("dissidentes") List<IndividualVote> dissenters) {}

    // ---------------------------------------------------------------- legislative proposals

    /** @param daysWithoutActivity Since the last processing step. */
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

    // ---------------------------------------------------------------- parties

    /**
     * @param averageCohesion     Average Rice index in the Plenary roll-call voting events (0 to 1).
     * @param governmentAlignment Guidance equal to the Governo guidance ÷ voting events where both gave Sim/Não
     *                            guidance.
     */
    public record Party(int id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name, @JsonProperty("bancada") int caucus, @JsonProperty("coesaoMedia") Double averageCohesion,
                          @JsonProperty("alinhamentoGoverno") Common.Indicator governmentAlignment, @JsonProperty("gastoTotal") BigDecimal totalSpending, @JsonProperty("gastoMedioPorDeputado") BigDecimal averageSpendingPerDeputy) {}

    public record Member(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("situacao") String situation) {}

    public record Migration(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("outroPartido") String otherParty, @JsonProperty("data") LocalDate date) {}

    public record CaucusMonth(@JsonProperty("mes") LocalDate month, @JsonProperty("deputados") int deputies) {}

    public record PartyDetail(@JsonProperty("partido") Party party, @JsonProperty("numeroEleitoral") Integer electoralNumber, @JsonProperty("urlLogo") String logoUrl, @JsonProperty("legislatura") int term,
                                 @JsonProperty("membros") List<Member> members, @JsonProperty("entradas") List<Migration> arrivals, @JsonProperty("saidas") List<Migration> departures,
                                 @JsonProperty("bancadaNoTempo") List<CaucusMonth> caucusOverTime) {}

    // ---------------------------------------------------------------- legislative bodies and agenda

    public record LegislativeBody(int id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name, @JsonProperty("tipo") String kind, @JsonProperty("situacao") String situation, @JsonProperty("membrosAtuais") int currentMembers) {}

    public record BodyMembership(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("cargo") String role, @JsonProperty("desde") LocalDate since) {}

    public record StalledProposal(@JsonProperty("proposicao") Common.LegislativeProposalRef proposal, @JsonProperty("desde") LocalDateTime since, @JsonProperty("dias") long days) {}

    public record LegislativeBodyDetail(int id, @JsonProperty("sigla") String acronym, @JsonProperty("nome") String name, @JsonProperty("apelido") String nickname, @JsonProperty("tipo") String kind, @JsonProperty("situacao") String situation,
                               @JsonProperty("casa") String house, @JsonProperty("sala") String room, @JsonProperty("ano") int year, @JsonProperty("membros") List<BodyMembership> members, @JsonProperty("reunioesRealizadas") int heldMeetings,
                               @JsonProperty("reunioesCanceladas") int canceledMeetings, @JsonProperty("presencaMedia") Double averageAttendance, @JsonProperty("proposicoesAguardando") int waitingProposals,
                               @JsonProperty("maisTempoParadas") List<StalledProposal> longestStalled) {}

    public record LegislativeEvent(int id, @JsonProperty("inicio") LocalDateTime start, @JsonProperty("fim") LocalDateTime end, @JsonProperty("tipo") String kind, @JsonProperty("situacao") String situation,
                         @JsonProperty("descricao") String description, String local, @JsonProperty("orgaos") List<String> bodies, @JsonProperty("urlPauta") String agendaUrl) {}

    // ---------------------------------------------------------------- parliamentary fronts

    public record ParliamentaryFront(int id, @JsonProperty("titulo") String title, @JsonProperty("legislatura") int term, @JsonProperty("coordenador") String coordinator, @JsonProperty("membros") int members) {}

    public record FrontMembership(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("cargo") String role) {}

    public record PartyCount(@JsonProperty("partido") String party, @JsonProperty("membros") int members) {}

    public record ParliamentaryFrontDetail(int id, @JsonProperty("titulo") String title, @JsonProperty("legislatura") int term, @JsonProperty("criacao") LocalDate creation, @JsonProperty("telefone") String phone,
                                @JsonProperty("situacao") String situation, @JsonProperty("urlDocumento") String documentUrl, @JsonProperty("coordenador") Common.DeputyRef coordinator,
                                @JsonProperty("membros") List<FrontMembership> members, @JsonProperty("porPartido") List<PartyCount> byParty) {}

    // ---------------------------------------------------------------- analyses

    /** @param groups The deputy's group in each clustering, in the order of {@code agrupamentos}. */
    public record Point(@JsonProperty("deputado") Common.DeputyRef deputy, double x, double y, @JsonProperty("votacoes") int votingEvents, @JsonProperty("grupos") List<Integer> groups) {}

    /**
     * @param explainedVariance How much of the voting differences the plane can show (0 to 1).
     * @param varianceX         Part of it shown by the x axis; {@code varianciaY}, by the y axis.
     * @param silhouettes       Average silhouette of each number of groups tested (−1 to 1).
     * @param suggestedK        Number of groups with the highest silhouette among the returned clusterings.
     */
    public record ProximityMap(@JsonProperty("legislatura") int term, @JsonProperty("votacoes") int votingEvents, @JsonProperty("deputados") int deputies, @JsonProperty("varianciaExplicada") double explainedVariance,
                                  @JsonProperty("varianciaX") double varianceX, @JsonProperty("varianciaY") double varianceY, @JsonProperty("pontos") List<Point> points,
                                  @JsonProperty("agrupamentos") List<Clustering> groupings, @JsonProperty("silhuetas") List<Silhouette> silhouettes, @JsonProperty("kSugerido") int suggestedK,
                                  @JsonProperty("partidos") List<PartyAgreement> parties) {}

    public record Clustering(int k, @JsonProperty("silhueta") double silhouette, @JsonProperty("grupos") List<Group> groups) {}

    /**
     * @param agreement Average agreement of this group's members with those of each group, in group order;
     *                  the group's own position is the internal agreement (null if there are no pairs).
     */
    public record Group(@JsonProperty("indice") int index, @JsonProperty("deputados") int deputies, @JsonProperty("medoide") Common.DeputyRef medoid, @JsonProperty("concordancia") List<Double> agreement) {}

    public record Silhouette(int k, @JsonProperty("valor") double value) {}

    public record PartyAgreement(@JsonProperty("partido") String party, @JsonProperty("deputados") int deputies, @JsonProperty("concordanciaInterna") Double internalAgreement) {}

    /**
     * @param jaccard  Members in common ÷ members of both fronts combined (0 to 1).
     * @param membersA Size of front A; {@code membrosB}, of front B.
     */
    public record Overlap(@JsonProperty("frenteA") Common.ParliamentaryFrontRef frontA, @JsonProperty("frenteB") Common.ParliamentaryFrontRef frontB, double jaccard, @JsonProperty("membrosEmComum") int membersInCommon,
                               @JsonProperty("membrosA") int membersA, @JsonProperty("membrosB") int membersB) {}

    /**
     * Allowance outlier lab.
     *
     * @param evaluatedCount Entries of the categories with a sufficient sample (30 or more).
     * @param histogram      Log-scale bins of the chosen category; empty without a category.
     */
    public record OutlierLab(@JsonProperty("ano") int year, @JsonProperty("criterio") OutlierCriterion criterion, @JsonProperty("categoria") Integer category, @JsonProperty("lancamentos") int entries, @JsonProperty("avaliados") int evaluatedCount,
                                      @JsonProperty("acima") int above, @JsonProperty("valorAcima") BigDecimal valueAbove, @JsonProperty("categorias") List<CategoryOutliers> categories,
                                      @JsonProperty("histograma") List<HistogramBin> histogram) {}

    public record OutlierCriterion(@JsonProperty("metodo") String method, @JsonProperty("parametro") double parameter, @JsonProperty("escala") String scale) {}

    /**
     * @param limit Amount above which (exclusive) the entry is unusual in the category; null if not evaluated.
     * @param note  AMOSTRA_PEQUENA (fewer than 30 entries, not evaluated) or MAD_ZERO_USOU_P90.
     */
    public record CategoryOutliers(int id, @JsonProperty("nome") String name, @JsonProperty("lancamentos") int entries, @JsonProperty("minimo") BigDecimal min, BigDecimal q1,
                                    @JsonProperty("mediana") BigDecimal median, BigDecimal q3, @JsonProperty("maximo") BigDecimal max, BigDecimal mad,
                                    @JsonProperty("limite") BigDecimal limit, @JsonProperty("acima") int above, @JsonProperty("valorAcima") BigDecimal valueAbove, @JsonProperty("observacao") String note) {}

    public record HistogramBin(@JsonProperty("inicio") BigDecimal start, @JsonProperty("fim") BigDecimal end, int total, @JsonProperty("acima") int above) {}

    /** @param timesLimit Amount ÷ category limit; {@code vezesMediana}, amount ÷ median. */
    public record UnusualEntry(@JsonProperty("deputado") Common.DeputyRef deputy, @JsonProperty("categoriaId") int categoryId, @JsonProperty("categoria") String category, @JsonProperty("fornecedorId") Integer supplierId,
                                    @JsonProperty("fornecedor") String supplier, String cnpjCpf, @JsonProperty("data") LocalDate date, @JsonProperty("numDocumento") String documentNumber,
                                    @JsonProperty("valor") BigDecimal value, @JsonProperty("limite") BigDecimal limit, @JsonProperty("mediana") BigDecimal median, @JsonProperty("vezesLimite") double timesLimit,
                                    @JsonProperty("vezesMediana") double timesMedian, @JsonProperty("urlDocumento") String documentUrl) {}

    public record Bottleneck(@JsonProperty("orgao") Common.LegislativeBodyRef body, @JsonProperty("passagens") int passages, @JsonProperty("medianaDias") double medianDays, @JsonProperty("p90Dias") double p90Days, @JsonProperty("paradasAgora") int stalledNow) {}

    // ---------------------------------------------------------------- references and status

    public record LegislativeTerm(int id, @JsonProperty("inicio") LocalDate start, @JsonProperty("fim") LocalDate end) {}

    public record References(@JsonProperty("legislaturas") List<LegislativeTerm> terms, @JsonProperty("legislaturaAtual") int currentTerm, @JsonProperty("ufs") List<Common.Item> states,
                              @JsonProperty("partidos") List<Common.Item> parties, @JsonProperty("temas") List<Common.Item> themes, @JsonProperty("categoriasDespesa") List<Common.Item> expenseCategories,
                              @JsonProperty("tiposProposicao") List<Common.Item> proposalKinds, @JsonProperty("situacoesProposicao") List<Common.Item> proposalSituations,
                              @JsonProperty("tiposEvento") List<Common.Item> eventKinds, @JsonProperty("comissoes") List<Common.Item> committees) {}

    public record Search(@JsonProperty("texto") String text, @JsonProperty("deputados") List<Common.Item> deputies, @JsonProperty("proposicoes") List<Common.Item> proposals,
                        @JsonProperty("partidos") List<Common.Item> parties, @JsonProperty("orgaos") List<Common.Item> bodies, @JsonProperty("frentes") List<Common.Item> fronts,
                        @JsonProperty("fornecedores") List<Common.Item> suppliers) {}

    /**
     * @param loadId Data load identifier in NexoPúblico.
     * @param origin URL of the Chamber file that was loaded (or of the API).
     * @param sha256 SHA-256 of the loaded file, to verify a copy; null for API data loads.
     */
    public record LatestDataLoad(@JsonProperty("recurso") String resource, @JsonProperty("ano") Integer year, @JsonProperty("concluidaEm") OffsetDateTime completedAt, @JsonProperty("linhas") Integer rows, @JsonProperty("cargaId") int loadId,
                              @JsonProperty("origem") String origin, String sha256) {}

    public record Totals(@JsonProperty("deputados") long deputies, @JsonProperty("proposicoes") long proposals, @JsonProperty("votacoes") long votingEvents, @JsonProperty("votos") long votes, @JsonProperty("despesas") long expenses, @JsonProperty("eventos") long events) {}

    /** @param dates Most recent dates in the database: reference for the queries' default periods. */
    public record DataStatus(@JsonProperty("cargas") List<LatestDataLoad> loads, @JsonProperty("totais") Totals totals, @JsonProperty("datas") DatabaseDates dates) {}

    public record DatabaseDates(@JsonProperty("ultimaVotacao") LocalDate lastVotingEvent, @JsonProperty("ultimoEvento") LocalDate lastEvent, @JsonProperty("anoDespesas") Integer expensesYear, @JsonProperty("anoTramitacoes") Integer proceedingsYear) {}

    /**
     * @param visits Distinct browsers per day; over a longer period, the sum of the days.
     * @param pages  Pages served by the site's server.
     */
    public record VisitsPeriod(@JsonProperty("inicio") LocalDate start, @JsonProperty("visitas") long visits, @JsonProperty("paginas") long pages) {}

    /**
     * @param since   First day with a count.
     * @param origins Origin of the visits and file accesses over the last 30 days.
     */
    /** @param total Null with fewer than 5 accounts: nothing is published. */
    public record PublicStats(Long total, @JsonProperty("porUf") List<PublicGroup> byState, @JsonProperty("porFaixa") List<PublicGroup> byBin, @JsonProperty("porPerfil") List<PublicGroup> byProfile,
                          @JsonProperty("uso") List<PublicUsage> usage) {}

    /**
     * Accounts that use a feature, with the same breakdowns and the same threshold.
     *
     * @param action   ALERTAS (follow at least one item) or CHAVES (have an active API key).
     * @param accounts Null with fewer accounts than the threshold: nothing is published.
     */
    public record PublicUsage(@JsonProperty("acao") String action, @JsonProperty("contas") Long accounts, @JsonProperty("porUf") List<PublicGroup> byState, @JsonProperty("porFaixa") List<PublicGroup> byBin, @JsonProperty("porPerfil") List<PublicGroup> byProfile) {}

    public record PublicGroup(@JsonProperty("grupo") String group, @JsonProperty("contas") long accounts) {}

    public record Visits(@JsonProperty("hoje") VisitsPeriod today, @JsonProperty("semana") VisitsPeriod week, @JsonProperty("mes") VisitsPeriod month, @JsonProperty("ano") VisitsPeriod year,
                          VisitsPeriod total, @JsonProperty("desde") LocalDate since, @JsonProperty("origens") VisitOrigins origins) {}

    /**
     * @param minPerOrigin Origins with fewer visits in the period appear summed under "*" (others).
     * @param visits       By kind ('pagina' or 'incorporado') and origin (Referer host of the day's first page;
     *                     "" = direct or unknown; "*" = others).
     * @param files        Requests by kind ('imagem', 'sitemap', 'feed', 'download') and detail.
     */
    public record VisitOrigins(@JsonProperty("inicio") LocalDate start, @JsonProperty("fim") LocalDate end, @JsonProperty("minimoPorOrigem") int minPerOrigin, @JsonProperty("visitas") List<VisitOrigin> visits,
                                 @JsonProperty("arquivos") List<FileAccess> files) {}

    public record VisitOrigin(@JsonProperty("tipo") String kind, @JsonProperty("origem") String origin, @JsonProperty("visitas") long visits) {}

    public record FileAccess(@JsonProperty("tipo") String kind, @JsonProperty("detalhe") String detail, @JsonProperty("requisicoes") long requestCount) {}

    /**
     * @param dataUpdatedAt Last completed data load: how far the displayed data goes.
     * @param rejections    Files whose last data load was rejected; their data stops at {@code ultimaBoaEm}.
     * @param warnings      Files whose last data load recorded a header change, without blocking the data load.
     * @param missingYears  Years not loaded yet, newest first; the automatic repair is loading them.
     */
    public record SourceStatus(TargetState api, @JsonProperty("arquivos") TargetState files, @JsonProperty("dadosAtualizadosEm") OffsetDateTime dataUpdatedAt,
                                @JsonProperty("recusas") List<PendingItem> rejections, @JsonProperty("avisos") List<PendingItem> warnings,
                                @JsonProperty("anosFaltando") List<Integer> missingYears) {}

    /**
     * @param state       ONLINE, LENTA, INSTAVEL, FORA or SEM_DADOS (no recent check).
     * @param since       Start of the current situation.
     * @param respondedAt Last response in the expected format.
     * @param publishedAt When the Chamber last published the bulk files (only in {@code arquivos}).
     */
    public record TargetState(@JsonProperty("estado") String state, @JsonProperty("desde") OffsetDateTime since, @JsonProperty("verificadoEm") OffsetDateTime checkedAt, @JsonProperty("latenciaMs") Integer latencyMs,
                             @JsonProperty("detalhe") String detail, @JsonProperty("respondeuEm") OffsetDateTime respondedAt, @JsonProperty("publicadoEm") OffsetDateTime publishedAt) {}

    /** @param reason FORMATO or SANIDADE for rejections; null for warnings. */
    public record PendingItem(@JsonProperty("recurso") String resource, @JsonProperty("ano") Integer year, @JsonProperty("quando") OffsetDateTime when, @JsonProperty("motivo") String reason, @JsonProperty("mensagem") String message,
                            @JsonProperty("ultimaBoaEm") OffsetDateTime lastGoodAt) {}

    public record DataLoad(int id, @JsonProperty("fonte") String source, @JsonProperty("recurso") String resource, @JsonProperty("origem") String origin, String status, @JsonProperty("iniciadaEm") OffsetDateTime startedAt,
                        @JsonProperty("concluidaEm") OffsetDateTime completedAt, @JsonProperty("linhasLidas") Integer rowsRead, @JsonProperty("linhasGravadas") Integer rowsWritten, @JsonProperty("erro") String error) {}
}
