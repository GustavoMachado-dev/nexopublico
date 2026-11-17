package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.accounts.QueryPublicUsageUsecase;
import br.dev.gfmachado.nexopublico.core.rule.PublishedGroups;
import br.dev.gfmachado.nexopublico.application.dto.query.AnalyzedVotingEventDTO;
import br.dev.gfmachado.nexopublico.application.dto.VisitsResultDTO;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.CodedEnum;
import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import br.dev.gfmachado.nexopublico.core.model.Visits;
import br.dev.gfmachado.nexopublico.core.model.query.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;
import br.dev.gfmachado.nexopublico.core.rule.DefaultPeriod;
import br.dev.gfmachado.nexopublico.core.model.query.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.model.query.VotingEventQueries;
import br.dev.gfmachado.nexopublico.presentation.request.QueriesRequest;
import br.dev.gfmachado.nexopublico.presentation.response.Common;
import br.dev.gfmachado.nexopublico.presentation.response.QueriesResponse;
import br.dev.gfmachado.nexopublico.presentation.validation.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.daysSince;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.indicator;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.brl;

/** Requests ↔ filters and query models ↔ responses of the other public queries. */
public final class QueriesMapper {

    static final int MAX_INTERVAL_DAYS = 366;

    private QueriesMapper() {}

    // ---------------------------------------------------------------- spending

    public static SpendingQueries.Filter filter(QueriesRequest.Spending r, int defaultYear) {
        return new SpendingQueries.Filter(r.year() != null ? r.year() : defaultYear, r.month(), r.party(), r.stateCode(),
                r.category());
    }

    public static SpendingQueries.SupplierFilter filter(QueriesRequest.Suppliers r, int defaultYear) {
        return new SpendingQueries.SupplierFilter(r.year() != null ? r.year() : defaultYear, r.search(), r.category(),
                Pagination.page(r.page()), Pagination.items(r.items()));
    }

    public static QueriesResponse.SpendingOverview overview(SpendingQueries.Filter f, SpendingQueries.Overview p) {
        return new QueriesResponse.SpendingOverview(f.year(), f.month(), brl(p.total()), p.entries(), p.deputies(),
                mean(p.total(), p.deputies()),
                p.monthlySeries().stream().map(QueriesMapper::monthAmount).toList(),
                p.byCategory().stream().map(QueriesMapper::category).toList(),
                p.topDeputies().stream().map(QueriesMapper::deputySpending).toList(),
                p.byParty().stream().map(g -> new QueriesResponse.PartySpending(g.acronym(), brl(g.total()),
                        g.deputies(), mean(g.total(), g.deputies()))).toList(),
                p.byDeputy().stream().map(QueriesMapper::deputySpending).toList(),
                p.byState().stream().map(g -> new QueriesResponse.StateSpending(g.stateCode(), brl(g.total()), g.deputies(),
                        mean(g.total(), g.deputies()))).toList());
    }

    public static QueriesResponse.Supplier supplier(SpendingQueries.Supplier f) {
        return new QueriesResponse.Supplier(f.id(), f.name(), f.cnpjCpf(), brl(f.total()), f.entries(),
                f.deputies());
    }

    public static QueriesResponse.SupplierDetail supplier(SpendingQueries.SupplierDetail f) {
        return new QueriesResponse.SupplierDetail(f.id(), f.name(), f.cnpjCpf(), f.year(), brl(f.total()),
                f.entries(), f.byDeputy().stream().map(QueriesMapper::deputySpending).toList(),
                f.monthlySeries().stream().map(QueriesMapper::monthAmount).toList(),
                f.byCategory().stream().map(QueriesMapper::category).toList());
    }

    private static QueriesResponse.MonthValue monthAmount(SpendingQueries.MonthValue v) {
        return new QueriesResponse.MonthValue(v.month(), brl(v.total()));
    }

    private static QueriesResponse.Category category(CategorySpending c) {
        return new QueriesResponse.Category(c.expenseKindId(), c.category(), brl(c.netTotal()), c.entries());
    }

    private static QueriesResponse.DeputySpending deputySpending(SpendingQueries.DeputySpending g) {
        return new QueriesResponse.DeputySpending(new Common.DeputyRef(g.id(), g.name(), g.party(), g.stateCode()),
                brl(g.total()), g.entries());
    }

    private static BigDecimal mean(long totalCents, int quantity) {
        return quantity == 0 ? null : brl(totalCents).divide(BigDecimal.valueOf(quantity), 2, RoundingMode.HALF_UP);
    }

    // ---------------------------------------------------------------- voting events

    /**
     * @param defaultEnd End when the request does not provide one: the most recent voting event in the database
     *                   (DefaultPeriod). Without a start, the window is {@link DefaultPeriod#VOTING_DAYS} days, or
     *                   {@link DefaultPeriod#SEARCH_DAYS} with a text or proposal search.
     */
    public static VotingEventQueries.Filter filter(QueriesRequest.VotingEvents r, LocalDate defaultEnd) {
        LocalDate end = r.endDate() != null ? r.endDate() : defaultEnd;
        boolean search = (r.search() != null && !r.search().isBlank()) || r.proposal() != null;
        LocalDate start = r.startDate() != null ? r.startDate()
                : end.minusDays(search ? DefaultPeriod.SEARCH_DAYS : DefaultPeriod.VOTING_DAYS);
        validateInterval(start, end);
        return new VotingEventQueries.Filter(start, end, r.body(), VotingOutcome.fromParameter(r.result()), r.nominal(),
                Boolean.TRUE.equals(r.narrow()), r.proposal(), r.search(), Pagination.page(r.page()),
                Pagination.items(r.items()));
    }

    public static QueriesResponse.VotingEvent votingEvent(VotingEventQueries.Listing v) {
        return new QueriesResponse.VotingEvent(v.id(), v.date(), v.body(), v.description(),
                Conversions.proposal(v.proposal()), v.approved(), Conversions.result(v.approved(), v.description()),
                new QueriesResponse.VoteTally(v.yes(), v.no(), v.others()), v.nominal());
    }

    public static QueriesResponse.VotingEventDetail votingEvent(AnalyzedVotingEventDTO a) {
        VotingEventQueries.Detail d = a.detail();
        return new QueriesResponse.VotingEventDetail(d.id(), d.date(), d.registryEntry(), Conversions.body(d.body()),
                d.eventId(), d.description(), d.approved(), Conversions.result(d.approved(), d.description()),
                new QueriesResponse.VoteTally(d.yes(), d.no(), d.others()),
                d.nominal(), Conversions.proposal(d.obj()),
                d.affected().stream().map(Conversions::proposal).toList(),
                d.guidances().stream().map(o -> new QueriesResponse.VotingGuidance(o.caucus(), o.guidance())).toList(),
                d.parties().stream().map(p -> new QueriesResponse.PartyInVotingEvent(p.acronym(), p.yes(), p.no(),
                        p.abstention(), p.obstruction(), p.guidance(), a.cohesion().get(p.acronym()))).toList(),
                d.votes().stream().map(QueriesMapper::individualVote).toList(),
                a.dissenters().stream().map(QueriesMapper::individualVote).toList());
    }

    private static QueriesResponse.IndividualVote individualVote(VotingEventQueries.IndividualVote v) {
        return new QueriesResponse.IndividualVote(new Common.DeputyRef(v.deputyId(), v.name(), v.party(), v.stateCode()),
                v.vote());
    }

    // ---------------------------------------------------------------- legislative proposals

    public static LegislativeProposalQueries.Filter filter(QueriesRequest.LegislativeProposals r) {
        if (r.submissionStart() != null && r.submissionEnd() != null
                && r.submissionEnd().isBefore(r.submissionStart())) {
            throw new InvalidParameterException("apresentacaoFim", "deve ser igual ou posterior a apresentacaoInicio");
        }
        LegislativeProposalQueries.SortOrder order = switch (r.sortBy() == null ? "" : r.sortBy()) {
            case "relevancia" -> LegislativeProposalQueries.SortOrder.RELEVANCE;
            case "apresentacao" -> LegislativeProposalQueries.SortOrder.PRESENTATION_DATE;
            case "ultimaTramitacao" -> LegislativeProposalQueries.SortOrder.LAST_PROCESSING_STEP;
            default -> r.q() == null || r.q().isBlank() ? LegislativeProposalQueries.SortOrder.PRESENTATION_DATE
                    : LegislativeProposalQueries.SortOrder.RELEVANCE;
        };
        return new LegislativeProposalQueries.Filter(r.q(), r.kind(), r.year(), r.number(), r.author(), r.authorParty(),
                r.theme(), r.situation(), r.body(), r.stalledForDays(), r.submissionStart(), r.submissionEnd(), order,
                Pagination.page(r.page()), Pagination.items(r.items()));
    }

    public static QueriesResponse.LegislativeProposal proposal(LegislativeProposalQueries.Listing p) {
        return new QueriesResponse.LegislativeProposal(p.id(), p.title(), p.kind(), p.synopsis(), p.submission(),
                p.situation(), p.currentBody(), p.lastProceeding(), daysSince(p.lastProceeding()), p.firstAuthor());
    }

    public static QueriesResponse.LegislativeProposalDetail proposal(LegislativeProposalQueries.Detail d) {
        List<String> words = d.keywords() == null ? List.of()
                : Arrays.stream(d.keywords().split("[,;]")).map(String::strip).filter(s -> !s.isEmpty()).toList();
        return new QueriesResponse.LegislativeProposalDetail(d.id(), d.title(), d.kindAcronym(), d.kind(), d.number(), d.year(),
                d.synopsis(), words, d.submission(), d.situation(), Conversions.body(d.currentBody()),
                Conversions.deputy(d.rapporteur()), d.regime(), d.dispatch(), d.lastProceeding(),
                daysSince(d.lastProceeding()), d.fullTextUrl(), Conversions.proposal(d.principal()),
                d.attached(),
                d.authors().stream().map(a -> new QueriesResponse.Author(a.name(), a.deputyId(), a.kind(),
                        a.proponent())).toList(),
                d.themes(),
                d.proceedings().stream().map(t -> new QueriesResponse.ProcessingStep(t.sequence(), t.dateTime(),
                        t.body(), t.kind(), t.situation(), t.dispatch())).toList(),
                d.votingEvents().stream().map(v -> new Common.VotingEventRef(v.id(), v.date(), v.body(), v.description(),
                        v.approved(), Conversions.result(v.approved(), v.description()))).toList());
    }

    // ---------------------------------------------------------------- parties

    public static QueriesResponse.Party party(PartyQueries.Listing p) {
        return new QueriesResponse.Party(p.id(), p.acronym(), p.name(), p.caucus(), p.averageCohesion(),
                indicator(p.alignedWithGovernment(), p.comparedVotingEvents()), brl(p.totalSpending()),
                mean(p.totalSpending(), p.deputiesWithSpending()));
    }

    public static QueriesResponse.PartyDetail party(PartyQueries.Detail d) {
        String acronym = d.summary().acronym();
        return new QueriesResponse.PartyDetail(party(d.summary()), d.electoralNumber(), d.logoUrl(),
                d.term(),
                d.members().stream().map(m -> new QueriesResponse.Member(
                        new Common.DeputyRef(m.deputyId(), m.name(), acronym, m.stateCode()), m.situation())).toList(),
                d.arrivals().stream().map(QueriesMapper::migration).toList(),
                d.departures().stream().map(QueriesMapper::migration).toList(),
                d.caucusOverTime().stream().map(b -> new QueriesResponse.CaucusMonth(b.month(), b.deputies())).toList());
    }

    private static QueriesResponse.Migration migration(PartyQueries.Migration m) {
        return new QueriesResponse.Migration(new Common.DeputyRef(m.deputyId(), m.name(), null, null),
                m.otherParty(), m.date());
    }

    // ---------------------------------------------------------------- legislative bodies and agenda

    public static LegislativeBodyQueries.Filter filter(QueriesRequest.LegislativeBodies r) {
        return new LegislativeBodyQueries.Filter(r.search(), r.kind(), r.activeOnes() == null || r.activeOnes(),
                Pagination.page(r.page()), Pagination.items(r.items()));
    }

    /** @param defaultStart Start when the request does not provide one (DefaultPeriod.agendaStart). */
    public static LegislativeBodyQueries.LegislativeEventFilter filter(QueriesRequest.LegislativeEvents r, LocalDate defaultStart) {
        LocalDate start = r.startDate() != null ? r.startDate() : defaultStart;
        LocalDate end = r.endDate() != null ? r.endDate() : start.plusDays(DefaultPeriod.AGENDA_DAYS);
        validateInterval(start, end);
        return new LegislativeBodyQueries.LegislativeEventFilter(start, end, r.body(), r.kind(), r.situation(),
                Pagination.page(r.page()), Pagination.items(r.items()));
    }

    public static QueriesResponse.LegislativeBody body(LegislativeBodyQueries.Listing o) {
        return new QueriesResponse.LegislativeBody(o.id(), o.acronym(), o.name(), o.kind(), o.situation(), o.currentMembers());
    }

    public static QueriesResponse.LegislativeBodyDetail body(LegislativeBodyQueries.Detail d) {
        return new QueriesResponse.LegislativeBodyDetail(d.id(), d.acronym(), d.name(), d.nickname(), d.kind(), d.situation(),
                d.house(), d.room(), d.year(),
                d.members().stream().map(m -> new QueriesResponse.BodyMembership(
                        new Common.DeputyRef(m.deputyId(), m.name(), m.party(), m.stateCode()), m.role(), m.start())).toList(),
                d.heldMeetings(), d.canceledMeetings(), d.averageAttendance(), d.waitingProposals(),
                d.mostStalled().stream().map(p -> new QueriesResponse.StalledProposal(
                        new Common.LegislativeProposalRef(p.id(), p.title(), p.synopsis()), p.since(), p.days())).toList());
    }

    public static QueriesResponse.LegislativeEvent event(LegislativeBodyQueries.LegislativeEvent e) {
        return new QueriesResponse.LegislativeEvent(e.id(), e.start(), e.end(), e.kind(), e.situation(), e.description(),
                e.local(), e.bodies(), e.agendaUrl());
    }

    // ---------------------------------------------------------------- parliamentary fronts

    public static ParliamentaryFrontQueries.Filter filter(QueriesRequest.ParliamentaryFronts r, int defaultTerm) {
        return new ParliamentaryFrontQueries.Filter(r.term() != null ? r.term() : defaultTerm, r.search(),
                Pagination.page(r.page()), Pagination.items(r.items()));
    }

    public static QueriesResponse.ParliamentaryFront front(ParliamentaryFrontQueries.Listing f) {
        return new QueriesResponse.ParliamentaryFront(f.id(), f.title(), f.term(), f.coordinator(), f.members());
    }

    public static QueriesResponse.ParliamentaryFrontDetail front(ParliamentaryFrontQueries.Detail d) {
        return new QueriesResponse.ParliamentaryFrontDetail(d.id(), d.title(), d.term(), d.creation(), d.phone(),
                d.situation(), d.documentUrl(), Conversions.deputy(d.coordinator()),
                d.members().stream().map(m -> new QueriesResponse.FrontMembership(
                        new Common.DeputyRef(m.deputyId(), m.name(), m.party(), m.stateCode()), m.title())).toList(),
                d.byParty().stream().map(c -> new QueriesResponse.PartyCount(c.acronym(), c.members())).toList());
    }

    // ---------------------------------------------------------------- analyses

    public static QueriesResponse.ProximityMap map(AnalysisQueries.ProximityMap m) {
        return new QueriesResponse.ProximityMap(m.term(), m.votingEvents(), m.deputies(),
                m.explainedVariance(), m.varianceX(), m.varianceY(),
                m.points().stream().map(p -> new QueriesResponse.Point(
                        new Common.DeputyRef(p.id(), p.name(), p.party(), p.stateCode()), p.x(), p.y(), p.votingEvents(),
                        Arrays.stream(p.groups()).boxed().toList())).toList(),
                m.groupings().stream().map(a -> new QueriesResponse.Clustering(a.k(), a.silhouette(),
                        a.groups().stream().map(g -> new QueriesResponse.Group(g.index(), g.deputies(),
                                new Common.DeputyRef(g.medoidId(), g.medoidName(), null, null),
                                Arrays.stream(g.agreement()).mapToObj(QueriesMapper::withoutNaN).toList())).toList()))
                        .toList(),
                m.silhouettes().stream().map(s -> new QueriesResponse.Silhouette(s.k(), s.value())).toList(),
                m.suggestedK(),
                m.parties().stream().map(p -> new QueriesResponse.PartyAgreement(p.party(), p.deputies(),
                        withoutNaN(p.internalAgreement()))).toList());
    }

    /** JSON has no NaN: agreement with no pairs to measure becomes null. */
    private static Double withoutNaN(double v) {
        return Double.isNaN(v) ? null : v;
    }

    public static QueriesResponse.Visits visits(VisitsResultDTO r) {
        Visits v = r.counts();
        OriginsAndAccesses o = r.origins();
        var origins = new QueriesResponse.VisitOrigins(o.start(), o.end(), o.minPerOrigin(),
                o.origins().stream().map(x -> new QueriesResponse.VisitOrigin(x.kind(), x.origin(), x.visits())).toList(),
                o.accesses().stream().map(x -> new QueriesResponse.FileAccess(x.kind(), x.detail(), x.requestCount())).toList());
        return new QueriesResponse.Visits(period(v.today()), period(v.week()), period(v.month()), period(v.year()),
                period(v.total()), v.since(), origins);
    }

    private static QueriesResponse.VisitsPeriod period(Visits.DatePeriod p) {
        return new QueriesResponse.VisitsPeriod(p.start(), p.visits(), p.pages());
    }

    public static QueriesResponse.SourceStatus source(ReferenceQueries.SourceStatus f) {
        return new QueriesResponse.SourceStatus(target(f.api()), target(f.files()), f.dataUpdatedAt(),
                f.rejections().stream().map(QueriesMapper::pendingItem).toList(),
                f.warnings().stream().map(QueriesMapper::pendingItem).toList());
    }

    private static QueriesResponse.TargetState target(ReferenceQueries.TargetState a) {
        return new QueriesResponse.TargetState(a.state(), a.since(), a.checkedAt(), a.latencyMs(), a.detail(),
                a.respondedAt(), a.publishedAt());
    }

    private static QueriesResponse.PendingItem pendingItem(ReferenceQueries.PendingItem p) {
        return new QueriesResponse.PendingItem(p.resource(), p.reference(), p.when(), p.reason(), p.message(),
                p.lastGoodAt());
    }

    /** Parameters accepted per method: fixed lists, so the lab's cache does not grow without bound. */
    static final Map<OutlierDetection.DetectionMethod, List<Double>> OUTLIER_PARAMETERS = Map.of(
            OutlierDetection.DetectionMethod.MAD, List.of(2.5, 3.0, 3.5, 5.0),
            OutlierDetection.DetectionMethod.IQR, List.of(1.5, 3.0),
            OutlierDetection.DetectionMethod.PERCENTILE, List.of(95.0, 99.0, 99.5, 99.9));
    private static final Map<OutlierDetection.DetectionMethod, Double> DEFAULT_PARAMETER = Map.of(
            OutlierDetection.DetectionMethod.MAD, 3.5, OutlierDetection.DetectionMethod.IQR, 1.5, OutlierDetection.DetectionMethod.PERCENTILE, 99.0);

    public static OutlierDetection.Criterion criterion(String method, Double parameter, String scale) {
        OutlierDetection.DetectionMethod m = enumOrError(OutlierDetection.DetectionMethod.class, "metodo", method);
        OutlierDetection.Scale e = enumOrError(OutlierDetection.Scale.class, "escala", scale);
        double p = parameter != null ? parameter : DEFAULT_PARAMETER.get(m);
        if (!OUTLIER_PARAMETERS.get(m).contains(p)) {
            throw new InvalidParameterException("parametro", "para " + m + ", use um de " + OUTLIER_PARAMETERS.get(m));
        }
        return new OutlierDetection.Criterion(m, p, e);
    }

    private static <E extends Enum<E> & CodedEnum> E enumOrError(Class<E> kind, String field, String value) {
        try {
            return CodedEnum.fromCode(kind, value.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidParameterException(field, "use um de " + Arrays.toString(kind.getEnumConstants()));
        }
    }

    public static QueriesResponse.OutlierLab outliers(AnalysisQueries.OutlierLab l) {
        return new QueriesResponse.OutlierLab(l.year(),
                new QueriesResponse.OutlierCriterion(l.criterion().method().code(), l.criterion().parameter(),
                        l.criterion().scale().code()),
                l.category(), l.entries(), l.evaluatedCount(), l.above(), brl(l.valueAbove()),
                l.categories().stream().map(c -> {
                    OutlierDetection.Summary r = c.summary();
                    return new QueriesResponse.CategoryOutliers(c.id(), c.name(), r.quantity(), brl(r.min()),
                            brl(r.q1()), brl(r.median()), brl(r.q3()), brl(r.max()), brl(r.mad()),
                            brl(r.limit()), r.above(), brl(r.valueAbove()),
                            r.note() == null ? null : r.note().code());
                }).toList(),
                l.histogram().stream().map(f -> new QueriesResponse.HistogramBin(brl(f.start()), brl(f.end()),
                        f.total(), f.above())).toList());
    }

    public static QueriesResponse.UnusualEntry unusualEntry(SpendingQueries.UnusualEntry l) {
        return new QueriesResponse.UnusualEntry(new Common.DeputyRef(l.deputyId(), l.deputy(), l.party(), l.stateCode()),
                l.categoryId(), l.category(), l.supplierId(), l.supplier(), l.cnpjCpf(), l.date(), l.documentNumber(),
                brl(l.value()), brl(l.limit()), brl(l.median()), ratio(l.value(), l.limit()),
                ratio(l.value(), l.median()), l.documentUrl());
    }

    private static double ratio(long value, long base) {
        return base <= 0 ? 0 : Math.round(value * 100.0 / base) / 100.0;
    }

    public static QueriesResponse.Overlap overlap(AnalysisQueries.Overlap s) {
        return new QueriesResponse.Overlap(new Common.ParliamentaryFrontRef(s.a().id(), s.a().title()),
                new Common.ParliamentaryFrontRef(s.b().id(), s.b().title()), s.jaccard(), s.inCommon(), s.membersA(), s.membersB());
    }

    public static QueriesResponse.Bottleneck bottleneck(AnalysisQueries.Bottleneck g) {
        return new QueriesResponse.Bottleneck(new Common.LegislativeBodyRef(g.bodyId(), g.acronym(), g.name()), g.passages(),
                g.medianDays(), g.p90Days(), g.stalledNow());
    }

    // ---------------------------------------------------------------- references

    public static QueriesResponse.References references(ReferenceQueries.References r, int currentTerm) {
        return new QueriesResponse.References(
                r.terms().stream().map(l -> new QueriesResponse.LegislativeTerm(l.id(), l.startDate(), l.endDate())).toList(),
                currentTerm,
                r.states().stream().map(Conversions::item).toList(), r.parties().stream().map(Conversions::item).toList(),
                r.themes().stream().map(Conversions::item).toList(),
                r.expenseCategories().stream().map(Conversions::item).toList(),
                r.proposalKinds().stream().map(Conversions::item).toList(),
                r.proposalSituations().stream().map(Conversions::item).toList(),
                r.eventKinds().stream().map(Conversions::item).toList(),
                r.bodies().stream().map(Conversions::item).toList());
    }

    public static QueriesResponse.Search search(String text, ReferenceQueries.GlobalSearch b) {
        return new QueriesResponse.Search(text, b.deputies().stream().map(Conversions::item).toList(),
                b.proposals().stream().map(Conversions::item).toList(), b.parties().stream().map(Conversions::item).toList(),
                b.bodies().stream().map(Conversions::item).toList(), b.fronts().stream().map(Conversions::item).toList(),
                b.suppliers().stream().map(Conversions::item).toList());
    }

    public static QueriesResponse.DataStatus situation(ReferenceQueries.DataStatus s) {
        ReferenceQueries.Totals t = s.totals();
        return new QueriesResponse.DataStatus(
                s.loads().stream().map(c -> new QueriesResponse.LatestDataLoad(c.resource(), c.reference(),
                        c.completedAt(), c.rows(), c.loadId(), c.origin(), c.sha256())).toList(),
                new QueriesResponse.Totals(t.deputies(), t.proposals(), t.votingEvents(), t.votes(), t.expenses(), t.events()),
                new QueriesResponse.DatabaseDates(s.dates().lastVotingEvent(), s.dates().lastEvent(), s.dates().expensesYear(),
                        s.dates().proceedingsYear()));
    }

    public static QueriesResponse.DataLoad load(ReferenceQueries.DataLoad c) {
        return new QueriesResponse.DataLoad(c.id(), c.source(), c.resource(), c.origin(), c.status(), c.startedAt(),
                c.completedAt(), c.rowsRead(), c.rowsWritten(), c.error());
    }

    // ----------------------------------------------------------------

    static void validateInterval(LocalDate start, LocalDate end) {
        if (end.isBefore(start)) throw new InvalidParameterException("dataFim", "deve ser igual ou posterior a dataInicio");
        if (ChronoUnit.DAYS.between(start, end) > MAX_INTERVAL_DAYS) {
            throw new InvalidParameterException("dataInicio", "o intervalo pode ter no máximo 1 ano");
        }
    }

    public static QueriesResponse.PublicStats publicUsage(QueryPublicUsageUsecase.PublicStats p) {
        return new QueriesResponse.PublicStats(p.total(), groups(p.byState()), groups(p.byBin()), groups(p.byProfile()),
                p.usage().stream().map(u -> new QueriesResponse.PublicUsage(u.action().code(), u.accounts(), groups(u.byState()),
                        groups(u.byBin()), groups(u.byProfile()))).toList());
    }

    private static List<QueriesResponse.PublicGroup> groups(List<PublishedGroups.Group> groups) {
        return groups.stream().map(g -> new QueriesResponse.PublicGroup(g.key(), g.accounts())).toList();
    }
}
