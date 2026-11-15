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
            SpendingQueries.Filter filter = QueriesMapper.filter(request, defaults.anoDespesas());
            return QueriesMapper.overview(filter, service.overview(filter));
        }

        @Override
        public PageResponse<QueriesResponse.Supplier> fornecedores(QueriesRequest.Suppliers request) {
            return Conversions.pagina(service.fornecedores(QueriesMapper.filter(request, defaults.anoDespesas())),
                    QueriesMapper::fornecedor);
        }

        @Override
        public QueriesResponse.SupplierDetail fornecedor(int id, Integer ano) {
            return QueriesMapper.fornecedor(service.fornecedor(id, ano != null ? ano : defaults.anoDespesas()));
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
            return Conversions.pagina(service.list(QueriesMapper.filter(request, defaults.votingEnd())),
                    QueriesMapper::votingEvent);
        }

        @Override
        public QueriesResponse.VotingEventDetail detalhe(String id) {
            return QueriesMapper.votingEvent(service.detalhe(id));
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
            return Conversions.pagina(service.list(QueriesMapper.filter(request)), QueriesMapper::proposicao);
        }

        @Override
        public QueriesResponse.LegislativeProposalDetail detalhe(int id, String client) {
            return QueriesMapper.proposicao(service.detalhe(id, client));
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
        public List<QueriesResponse.Party> list(Integer legislatura) {
            return service.list(legislatura != null ? legislatura : references.legislaturaAtual()).stream()
                    .map(QueriesMapper::partido).toList();
        }

        @Override
        public QueriesResponse.PartyDetail detalhe(int id, Integer legislatura) {
            return QueriesMapper.partido(service.detalhe(id,
                    legislatura != null ? legislatura : references.legislaturaAtual()));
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
            return Conversions.pagina(service.list(QueriesMapper.filter(request)), QueriesMapper::orgao);
        }

        @Override
        public QueriesResponse.LegislativeBodyDetail detalhe(int id, Integer ano) {
            return QueriesMapper.orgao(service.detalhe(id, ano != null ? ano : defaults.eventsYear()));
        }

        @Override
        public PageResponse<QueriesResponse.LegislativeEvent> eventos(QueriesRequest.LegislativeEvents request) {
            return Conversions.pagina(service.eventos(QueriesMapper.filter(request, defaults.agendaStart())),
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
            return Conversions.pagina(service.list(QueriesMapper.filter(request, references.legislaturaAtual())),
                    QueriesMapper::frente);
        }

        @Override
        public QueriesResponse.ParliamentaryFrontDetail detalhe(int id) {
            return QueriesMapper.frente(service.detalhe(id));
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
        public QueriesResponse.ProximityMap proximity(Integer legislatura) {
            return QueriesMapper.map(service.proximityMap(
                    legislatura != null ? legislatura : references.legislaturaAtual()));
        }

        @Override
        public List<QueriesResponse.Overlap> frentes(Integer legislatura, int minimoMembros, int limite) {
            return service.frontOverlap(legislatura != null ? legislatura : references.legislaturaAtual(),
                    minimoMembros, limite).stream().map(QueriesMapper::overlap).toList();
        }

        @Override
        public QueriesResponse.OutlierLab outliers(Integer ano, Integer categoria, String metodo, Double parametro,
                                                              String escala) {
            return QueriesMapper.outliers(service.outliers(ano != null ? ano : defaults.anoDespesas(), knownCategory(categoria),
                    QueriesMapper.criterio(metodo, parametro, escala)));
        }

        /**
         * Category fora da lista de referência vira null (sem histograma), como um parâmetro desconhecido em
         * /outliers: assim cada id inventado não vira uma entrada nova no cache do laboratório.
         */
        private Integer knownCategory(Integer categoria) {
            if (categoria == null) return null;
            String id = String.valueOf(categoria);
            boolean known = references.references(references.legislaturaAtual()).categoriasDespesa().stream()
                    .anyMatch(c -> id.equals(c.id()));
            return known ? categoria : null;
        }

        @Override
        public PageResponse<QueriesResponse.UnusualEntry> unusualEntries(
                Integer ano, Integer categoria, String metodo, Double parametro, String escala, String ordem,
                Integer pagina, Integer itens) {
            return Conversions.pagina(service.unusualEntries(new ListUnusualEntriesUsecase.Input(
                            ano != null ? ano : defaults.anoDespesas(), knownCategory(categoria),
                            QueriesMapper.criterio(metodo, parametro, escala), ordem, Pagination.pagina(pagina), Pagination.itens(itens))),
                    QueriesMapper::unusualEntry);
        }

        @Override
        public List<QueriesResponse.Bottleneck> bottlenecks(Integer ano, List<String> tipo, int minimoPassagens) {
            return service.bottlenecks(ano != null ? ano : defaults.anoTramitacoes(), tipo == null ? List.of() : tipo,
                    minimoPassagens).stream().map(QueriesMapper::bottleneck).toList();
        }
    }

    @RestController
    public static class References implements QueriesApi.References {
        private final ReferencesService service;
        private final SourceService fonte;
        private final VisitsService visitas;
        private final AccountsService contas;

        public References(ReferencesService service, SourceService fonte, VisitsService visitas, AccountsService contas) {
            this.service = service;
            this.fonte = fonte;
            this.visitas = visitas;
            this.contas = contas;
        }

        @Override
        public QueriesResponse.References references(Integer legislatura) {
            int atual = service.legislaturaAtual();
            return QueriesMapper.references(service.references(legislatura != null ? legislatura : atual), atual);
        }

        @Override
        public QueriesResponse.Search find(String q, int limite) {
            return QueriesMapper.busca(q, service.search(q, limite));
        }

        @Override
        public QueriesResponse.DataStatus dataStatus() {
            return QueriesMapper.situacao(service.dataStatus());
        }

        @Override
        public QueriesResponse.SourceStatus sourceStatus() {
            return QueriesMapper.fonte(fonte.situacao());
        }

        @Override
        public QueriesResponse.Visits visitas() {
            return QueriesMapper.visitas(visitas.runQuery(Dates.hoje()));
        }

        @Override
        public QueriesResponse.PublicStats publicUsage() {
            return QueriesMapper.publicUsage(contas.publicUsage(Dates.hoje()));
        }
    }
}
