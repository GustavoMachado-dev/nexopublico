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

/**
 * Groups the public query controllers, with one class per QueriesApi interface.
 * Each controller delegates queries to application services and maps the results
 * to API responses.
 */
public final class QueriesController {

    /** The outer class serves as a namespace for the nested controllers. */
    private QueriesController() {}

    /** Exposes public queries for spending totals and suppliers. */
    @RestController
    public static class Spending implements QueriesApi.Spending {
        private final SpendingService service;
        private final DefaultPeriods defaults;

        /** Receives the spending service and the provider of default periods. */
        public Spending(SpendingService service, DefaultPeriods defaults) {
            this.service = service;
            this.defaults = defaults;
        }

        /** Uses the same spending filter to run the query and build the overview. */
        @Override
        public QueriesResponse.SpendingOverview overview(QueriesRequest.Spending request) {
            SpendingQueries.Filter filter = QueriesMapper.filter(
                request,
                defaults.expensesYear()
            );
            return QueriesMapper.overview(
                filter,
                service.overview(filter)
            );
        }

        /** Lists suppliers using the request filters and the default expenses year. */
        @Override
        public PageResponse<QueriesResponse.Supplier> suppliers(QueriesRequest.Suppliers request) {
            return Conversions.page(
                service.suppliers(
                    QueriesMapper.filter(
                        request,
                        defaults.expensesYear()
                    )
                ),
                QueriesMapper::supplier
            );
        }

        /** Loads a supplier by ID, using the default expenses year when the year is omitted. */
        @Override
        public QueriesResponse.SupplierDetail supplier(int id, Integer year) {
            return QueriesMapper.supplier(
                service.supplier(
                    id,
                    year != null ? year : defaults.expensesYear()
                )
            );
        }
    }

    /** Exposes public voting event queries. */
    @RestController
    public static class VotingEvents implements QueriesApi.VotingEvents {
        private final VotingEventsService service;
        private final DefaultPeriods defaults;

        /** Receives the voting event service and the provider of the default voting end date. */
        public VotingEvents(VotingEventsService service, DefaultPeriods defaults) {
            this.service = service;
            this.defaults = defaults;
        }

        /** Lists voting events using the request filters and the default end date. */
        @Override
        public PageResponse<QueriesResponse.VotingEvent> list(QueriesRequest.VotingEvents request) {
            return Conversions.page(
                service.list(
                    QueriesMapper.filter(
                        request,
                        defaults.votingEnd()
                    )
                ),
                QueriesMapper::votingEvent
            );
        }

        /** Returns the details of the voting event identified by the request. */
        @Override
        public QueriesResponse.VotingEventDetail detail(String id) {
            return QueriesMapper.votingEvent(
                service.detail(id)
            );
        }
    }

    /** Exposes public legislative proposal queries. */
    @RestController
    public static class LegislativeProposals implements QueriesApi.LegislativeProposals {
        private final LegislativeProposalsService service;

        /** Receives the service used to list and look up legislative proposals. */
        public LegislativeProposals(LegislativeProposalsService service) {
            this.service = service;
        }

        /** Applies the request filters and maps the proposal results to a page. */
        @Override
        public PageResponse<QueriesResponse.LegislativeProposal> list(QueriesRequest.LegislativeProposals request) {
            return Conversions.page(
                service.list(
                    QueriesMapper.filter(request)
                ),
                QueriesMapper::proposal
            );
        }

        /** Looks up the proposal by ID and passes the supplied client value to the service. */
        @Override
        public QueriesResponse.LegislativeProposalDetail detail(int id, String client) {
            return QueriesMapper.proposal(
                service.detail(
                    id,
                    client
                )
            );
        }
    }

    /** Exposes public party queries by legislative term. */
    @RestController
    public static class Parties implements QueriesApi.Parties {
        private final PartiesService service;
        private final ReferencesService references;

        /** Receives the party service and the reference service used to resolve the current term. */
        public Parties(PartiesService service, ReferencesService references) {
            this.service = service;
            this.references = references;
        }

        /** Lists parties for the selected term, defaulting to the current term. */
        @Override
        public List<QueriesResponse.Party> list(Integer term) {
            return service.list(
                term != null ? term : references.currentTerm()
            )
                .stream()
                .map(QueriesMapper::party)
                .toList();
        }

        /** Loads a party by ID for the selected term, defaulting to the current term. */
        @Override
        public QueriesResponse.PartyDetail detail(int id, Integer term) {
            return QueriesMapper.party(
                service.detail(
                    id,
                    term != null ? term : references.currentTerm()
                )
            );
        }
    }

    /** Exposes public queries for legislative bodies and their events. */
    @RestController
    public static class LegislativeBodies implements QueriesApi.LegislativeBodies {
        private final LegislativeBodiesService service;
        private final DefaultPeriods defaults;

        /** Receives the legislative body service and the provider of default event periods. */
        public LegislativeBodies(LegislativeBodiesService service, DefaultPeriods defaults) {
            this.service = service;
            this.defaults = defaults;
        }

        /** Applies the request filters and maps the matching legislative bodies to a page. */
        @Override
        public PageResponse<QueriesResponse.LegislativeBody> list(QueriesRequest.LegislativeBodies request) {
            return Conversions.page(
                service.list(
                    QueriesMapper.filter(request)
                ),
                QueriesMapper::body
            );
        }

        /** Loads a legislative body by ID and uses the default events year when the year is omitted. */
        @Override
        public QueriesResponse.LegislativeBodyDetail detail(int id, Integer year) {
            return QueriesMapper.body(
                service.detail(
                    id,
                    year != null ? year : defaults.eventsYear()
                )
            );
        }

        /** Lists legislative events using the request filters and the default agenda start date. */
        @Override
        public PageResponse<QueriesResponse.LegislativeEvent> events(QueriesRequest.LegislativeEvents request) {
            return Conversions.page(
                service.events(
                    QueriesMapper.filter(
                        request,
                        defaults.agendaStart()
                    )
                ),
                QueriesMapper::event
            );
        }
    }

    /** Exposes public parliamentary front queries. */
    @RestController
    public static class ParliamentaryFronts implements QueriesApi.ParliamentaryFronts {
        private final ParliamentaryFrontsService service;
        private final ReferencesService references;

        /** Receives the parliamentary front service and the reference service for term defaults. */
        public ParliamentaryFronts(ParliamentaryFrontsService service, ReferencesService references) {
            this.service = service;
            this.references = references;
        }

        /** Lists parliamentary fronts using the request filters and the current term as a default. */
        @Override
        public PageResponse<QueriesResponse.ParliamentaryFront> list(QueriesRequest.ParliamentaryFronts request) {
            return Conversions.page(
                service.list(
                    QueriesMapper.filter(
                        request,
                        references.currentTerm()
                    )
                ),
                QueriesMapper::front
            );
        }

        /** Loads the details of the parliamentary front identified by the request. */
        @Override
        public QueriesResponse.ParliamentaryFrontDetail detail(int id) {
            return QueriesMapper.front(
                service.detail(id)
            );
        }
    }

    /** Exposes proximity, front overlap, spending outlier and bottleneck analyses. */
    @RestController
    public static class Analyses implements QueriesApi.Analyses {
        private final AnalysisService service;
        private final ReferencesService references;
        private final DefaultPeriods defaults;

        /** Receives the analysis and reference services along with the default period provider. */
        public Analyses(AnalysisService service, ReferencesService references, DefaultPeriods defaults) {
            this.service = service;
            this.references = references;
            this.defaults = defaults;
        }

        /** Returns the proximity map for the selected legislative term, defaulting to the current term. */
        @Override
        public QueriesResponse.ProximityMap proximity(Integer term) {
            return QueriesMapper.map(
                service.proximityMap(
                    term != null ? term : references.currentTerm()
                )
            );
        }

        /** Lists front overlaps for the selected term using the requested member threshold and limit. */
        @Override
        public List<QueriesResponse.Overlap> fronts(Integer term, int minMembers, int limit) {
            return service.frontOverlap(
                term != null ? term : references.currentTerm(),
                minMembers,
                limit
            )
                .stream()
                .map(QueriesMapper::overlap)
                .toList();
        }

        /** Returns spending outlier results using the validated category and the requested criterion. */
        @Override
        public QueriesResponse.OutlierLab outliers(Integer year, Integer category, String method, Double parameter,
                                                   String scale) {
            return QueriesMapper.outliers(
                service.outliers(
                    year != null ? year : defaults.expensesYear(),
                    knownCategory(category),
                    QueriesMapper.criterion(
                        method,
                        parameter,
                        scale
                    )
                )
            );
        }

        /**
         * Checks the category against the expense categories for the current term.
         * A missing or unlisted category becomes null so the outlier analysis skips
         * the histogram and avoids a separate cache entry for each unknown ID.
         */
        private Integer knownCategory(Integer category) {
            if (category == null) return null;
            String id = String.valueOf(category);
            boolean known = references.references(
                references.currentTerm()
            )
                .expenseCategories()
                .stream()
                .anyMatch(c -> id.equals(c.id()));
            return known ? category : null;
        }

        /** Returns a page of unusual entries using the same category and criterion rules as the outlier query. */
        @Override
        public PageResponse<QueriesResponse.UnusualEntry> unusualEntries(
                Integer year, Integer category, String method, Double parameter, String scale, String order,
                Integer page, Integer items) {
            return Conversions.page(
                service.unusualEntries(
                    new ListUnusualEntriesUsecase.Input(
                        year != null ? year : defaults.expensesYear(),
                        knownCategory(category),
                        QueriesMapper.criterion(
                            method,
                            parameter,
                            scale
                        ),
                        order,
                        Pagination.page(page),
                        Pagination.items(items)
                    )
                ),
                QueriesMapper::unusualEntry
            );
        }

        /**
         * Lists bottlenecks using the requested year and minimum number of passages.
         * Defaults to the proceedings year when none is supplied and passes an empty
         * list to the service when no kinds are specified.
         */
        @Override
        public List<QueriesResponse.Bottleneck> bottlenecks(Integer year, List<String> kind, int minPassages) {
            return service.bottlenecks(
                year != null ? year : defaults.proceedingsYear(),
                kind == null ? List.of() : kind,
                minPassages
            )
                .stream()
                .map(QueriesMapper::bottleneck)
                .toList();
        }
    }

    /** Exposes reference data, search, data and source status, and public usage statistics. */
    @RestController
    public static class References implements QueriesApi.References {
        private final ReferencesService service;
        private final SourceService source;
        private final VisitsService visits;
        private final AccountsService accounts;

        /** Receives the services for reference data, source status, visits and account usage. */
        public References(ReferencesService service, SourceService source, VisitsService visits, AccountsService accounts) {
            this.service = service;
            this.source = source;
            this.visits = visits;
            this.accounts = accounts;
        }

        /** Loads reference data for the requested term and includes the current term in the response. */
        @Override
        public QueriesResponse.References references(Integer term) {
            int current = service.currentTerm();
            return QueriesMapper.references(
                service.references(
                    term != null ? term : current
                ),
                current
            );
        }

        /** Runs the search with the requested limit and includes the query text in the response. */
        @Override
        public QueriesResponse.Search find(String q, int limit) {
            return QueriesMapper.search(
                q,
                service.search(
                    q,
                    limit
                )
            );
        }

        /** Maps the data status reported by the reference service to the public response. */
        @Override
        public QueriesResponse.DataStatus dataStatus() {
            return QueriesMapper.situation(
                service.dataStatus()
            );
        }

        /** Returns the status reported by the source service. */
        @Override
        public QueriesResponse.SourceStatus sourceStatus() {
            return QueriesMapper.source(
                source.situation()
            );
        }

        /** Returns visit statistics using the current application date as the query reference. */
        @Override
        public QueriesResponse.Visits visits() {
            return QueriesMapper.visits(
                visits.runQuery(Dates.today())
            );
        }

        /** Returns public account usage statistics using the current application date as the query reference. */
        @Override
        public QueriesResponse.PublicStats publicUsage() {
            return QueriesMapper.publicUsage(
                accounts.publicUsage(Dates.today())
            );
        }
    }
}
