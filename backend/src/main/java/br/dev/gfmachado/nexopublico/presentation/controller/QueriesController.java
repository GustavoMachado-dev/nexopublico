package br.dev.gfmachado.nexopublico.presentation.controller;

import br.dev.gfmachado.nexopublico.application.service.AnalysisService;
import br.dev.gfmachado.nexopublico.application.service.SourceService;
import br.dev.gfmachado.nexopublico.application.service.ParliamentaryFrontsService;
import br.dev.gfmachado.nexopublico.application.service.SpendingService;
import br.dev.gfmachado.nexopublico.application.service.LegislativeBodiesService;
import br.dev.gfmachado.nexopublico.application.service.PartiesService;
import br.dev.gfmachado.nexopublico.application.service.LegislativeProposalsService;
import br.dev.gfmachado.nexopublico.application.service.ReferencesService;
import br.dev.gfmachado.nexopublico.application.service.AccountsService;
import br.dev.gfmachado.nexopublico.application.service.VisitsService;
import br.dev.gfmachado.nexopublico.application.service.VotingEventsService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.analyses.ListUnusualEntriesUsecase;
import br.dev.gfmachado.nexopublico.core.model.query.SpendingQueries;
import br.dev.gfmachado.nexopublico.presentation.api.QueriesApi;
import br.dev.gfmachado.nexopublico.presentation.mapping.QueriesMapper;
import br.dev.gfmachado.nexopublico.presentation.mapping.Conversions;
import br.dev.gfmachado.nexopublico.presentation.mapping.Dates;
import br.dev.gfmachado.nexopublico.presentation.mapping.DefaultPeriods;
import br.dev.gfmachado.nexopublico.presentation.mapping.Pagination;
import br.dev.gfmachado.nexopublico.presentation.request.QueriesRequest;
import br.dev.gfmachado.nexopublico.presentation.response.QueriesResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Controllers das consultas públicas, um por interface de QueriesApi. */
public final class QueriesController {

    private QueriesController() {}

    @RestController
    public static class Spending implements QueriesApi.Spending {
        private final SpendingService service;
        private final DefaultPeriods defaults;

        public Spending(SpendingService service, DefaultPeriods defaults) {
            this.service = service;
            this.defaults = defaults;
        }

        @Override
        public QueriesResponse.SpendingOverview overview(QueriesRequest.Spending request) {
            SpendingQueries.Filter filter = QueriesMapper.filter(request, defaults.expensesYear());
            return QueriesMapper.overview(filter, service.overview(filter));
        }

        @Override
        public PageResponse<QueriesResponse.Supplier> suppliers(QueriesRequest.Suppliers request) {
            return Conversions.page(service.suppliers(QueriesMapper.filter(request, defaults.expensesYear())),
                    QueriesMapper::supplier);
        }

        @Override
        public QueriesResponse.SupplierDetail supplier(int id, Integer year) {
            return QueriesMapper.supplier(service.supplier(id, year != null ? year : defaults.expensesYear()));
        }
    }

    @RestController
    public static class VotingEvents implements QueriesApi.VotingEvents {
        private final VotingEventsService service;
        private final DefaultPeriods defaults;

        public VotingEvents(VotingEventsService service, DefaultPeriods defaults) {
            this.service = service;
            this.defaults = defaults;
        }

        @Override
        public PageResponse<QueriesResponse.VotingEvent> list(QueriesRequest.VotingEvents request) {
            return Conversions.page(service.list(QueriesMapper.filter(request, defaults.votingEnd())),
                    QueriesMapper::votingEvent);
        }

        @Override
        public QueriesResponse.VotingEventDetail detail(String id) {
            return QueriesMapper.votingEvent(service.detail(id));
        }
    }

    @RestController
    public static class LegislativeProposals implements QueriesApi.LegislativeProposals {
        private final LegislativeProposalsService service;

        public LegislativeProposals(LegislativeProposalsService service) {
            this.service = service;
        }

        @Override
        public PageResponse<QueriesResponse.LegislativeProposal> list(QueriesRequest.LegislativeProposals request) {
            return Conversions.page(service.list(QueriesMapper.filter(request)), QueriesMapper::proposal);
        }

        @Override
        public QueriesResponse.LegislativeProposalDetail detail(int id, String client) {
            return QueriesMapper.proposal(service.detail(id, client));
        }
    }

    @RestController
    public static class Parties implements QueriesApi.Parties {
        private final PartiesService service;
        private final ReferencesService references;

        public Parties(PartiesService service, ReferencesService references) {
            this.service = service;
            this.references = references;
        }

        @Override
        public List<QueriesResponse.Party> list(Integer term) {
            return service.list(term != null ? term : references.currentTerm()).stream()
                    .map(QueriesMapper::party).toList();
        }

        @Override
        public QueriesResponse.PartyDetail detail(int id, Integer term) {
            return QueriesMapper.party(service.detail(id,
                    term != null ? term : references.currentTerm()));
        }
    }

    @RestController
    public static class LegislativeBodies implements QueriesApi.LegislativeBodies {
        private final LegislativeBodiesService service;
        private final DefaultPeriods defaults;

        public LegislativeBodies(LegislativeBodiesService service, DefaultPeriods defaults) {
            this.service = service;
            this.defaults = defaults;
        }

        @Override
        public PageResponse<QueriesResponse.LegislativeBody> list(QueriesRequest.LegislativeBodies request) {
            return Conversions.page(service.list(QueriesMapper.filter(request)), QueriesMapper::body);
        }

        @Override
        public QueriesResponse.LegislativeBodyDetail detail(int id, Integer year) {
            return QueriesMapper.body(service.detail(id, year != null ? year : defaults.eventsYear()));
        }

        @Override
        public PageResponse<QueriesResponse.LegislativeEvent> events(QueriesRequest.LegislativeEvents request) {
            return Conversions.page(service.events(QueriesMapper.filter(request, defaults.agendaStart())),
                    QueriesMapper::event);
        }
    }

    @RestController
    public static class ParliamentaryFronts implements QueriesApi.ParliamentaryFronts {
        private final ParliamentaryFrontsService service;
        private final ReferencesService references;

        public ParliamentaryFronts(ParliamentaryFrontsService service, ReferencesService references) {
            this.service = service;
            this.references = references;
        }

        @Override
        public PageResponse<QueriesResponse.ParliamentaryFront> list(QueriesRequest.ParliamentaryFronts request) {
            return Conversions.page(service.list(QueriesMapper.filter(request, references.currentTerm())),
                    QueriesMapper::front);
        }

        @Override
        public QueriesResponse.ParliamentaryFrontDetail detail(int id) {
            return QueriesMapper.front(service.detail(id));
        }
    }

    @RestController
    public static class Analyses implements QueriesApi.Analyses {
        private final AnalysisService service;
        private final ReferencesService references;
        private final DefaultPeriods defaults;

        public Analyses(AnalysisService service, ReferencesService references, DefaultPeriods defaults) {
            this.service = service;
            this.references = references;
            this.defaults = defaults;
        }

        @Override
        public QueriesResponse.ProximityMap proximity(Integer term) {
            return QueriesMapper.map(service.proximityMap(
                    term != null ? term : references.currentTerm()));
        }

        @Override
        public List<QueriesResponse.Overlap> fronts(Integer term, int minMembers, int limit) {
            return service.frontOverlap(term != null ? term : references.currentTerm(),
                    minMembers, limit).stream().map(QueriesMapper::overlap).toList();
        }

        @Override
        public QueriesResponse.OutlierLab outliers(Integer year, Integer category, String method, Double parameter,
                                                              String scale) {
            return QueriesMapper.outliers(service.outliers(year != null ? year : defaults.expensesYear(), knownCategory(category),
                    QueriesMapper.criterion(method, parameter, scale)));
        }

        /**
         * Category fora da lista de referência vira null (sem histograma), como um parâmetro desconhecido em
         * /outliers: assim cada id inventado não vira uma entrada nova no cache do laboratório.
         */
        private Integer knownCategory(Integer category) {
            if (category == null) return null;
            String id = String.valueOf(category);
            boolean known = references.references(references.currentTerm()).expenseCategories().stream()
                    .anyMatch(c -> id.equals(c.id()));
            return known ? category : null;
        }

        @Override
        public PageResponse<QueriesResponse.UnusualEntry> unusualEntries(
                Integer year, Integer category, String method, Double parameter, String scale, String order,
                Integer page, Integer items) {
            return Conversions.page(service.unusualEntries(new ListUnusualEntriesUsecase.Input(
                            year != null ? year : defaults.expensesYear(), knownCategory(category),
                            QueriesMapper.criterion(method, parameter, scale), order, Pagination.page(page), Pagination.items(items))),
                    QueriesMapper::unusualEntry);
        }

        @Override
        public List<QueriesResponse.Bottleneck> bottlenecks(Integer year, List<String> kind, int minPassages) {
            return service.bottlenecks(year != null ? year : defaults.proceedingsYear(), kind == null ? List.of() : kind,
                    minPassages).stream().map(QueriesMapper::bottleneck).toList();
        }
    }

    @RestController
    public static class References implements QueriesApi.References {
        private final ReferencesService service;
        private final SourceService source;
        private final VisitsService visits;
        private final AccountsService accounts;

        public References(ReferencesService service, SourceService source, VisitsService visits, AccountsService accounts) {
            this.service = service;
            this.source = source;
            this.visits = visits;
            this.accounts = accounts;
        }

        @Override
        public QueriesResponse.References references(Integer term) {
            int current = service.currentTerm();
            return QueriesMapper.references(service.references(term != null ? term : current), current);
        }

        @Override
        public QueriesResponse.Search find(String q, int limit) {
            return QueriesMapper.search(q, service.search(q, limit));
        }

        @Override
        public QueriesResponse.DataStatus dataStatus() {
            return QueriesMapper.situation(service.dataStatus());
        }

        @Override
        public QueriesResponse.SourceStatus sourceStatus() {
            return QueriesMapper.source(source.situation());
        }

        @Override
        public QueriesResponse.Visits visits() {
            return QueriesMapper.visits(visits.runQuery(Dates.today()));
        }

        @Override
        public QueriesResponse.PublicStats publicUsage() {
            return QueriesMapper.publicUsage(accounts.publicUsage(Dates.today()));
        }
    }
}
