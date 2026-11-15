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
import br.dev.gfmachado.nexopublico.application.usecases.cases.analises.ListUnusualEntriesUsecase;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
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
        private final DefaultPeriods padrao;

        public Spending(SpendingService service, DefaultPeriods padrao) {
            this.service = service;
            this.padrao = padrao;
        }

        @Override
        public QueriesResponse.SpendingOverview panorama(QueriesRequest.Spending request) {
            SpendingQueries.Filter filtro = QueriesMapper.filtro(request, padrao.anoDespesas());
            return QueriesMapper.panorama(filtro, service.panorama(filtro));
        }

        @Override
        public PageResponse<QueriesResponse.Supplier> fornecedores(QueriesRequest.Suppliers request) {
            return Conversions.pagina(service.fornecedores(QueriesMapper.filtro(request, padrao.anoDespesas())),
                    QueriesMapper::fornecedor);
        }

        @Override
        public QueriesResponse.SupplierDetail fornecedor(int id, Integer ano) {
            return QueriesMapper.fornecedor(service.fornecedor(id, ano != null ? ano : padrao.anoDespesas()));
        }
    }

    @RestController
    public static class VotingEvents implements QueriesApi.VotingEvents {
        private final VotingEventsService service;
        private final DefaultPeriods padrao;

        public VotingEvents(VotingEventsService service, DefaultPeriods padrao) {
            this.service = service;
            this.padrao = padrao;
        }

        @Override
        public PageResponse<QueriesResponse.VotingEvent> listar(QueriesRequest.VotingEvents request) {
            return Conversions.pagina(service.listar(QueriesMapper.filtro(request, padrao.fimVotacoes())),
                    QueriesMapper::votacao);
        }

        @Override
        public QueriesResponse.VotingEventDetail detalhe(String id) {
            return QueriesMapper.votacao(service.detalhe(id));
        }
    }

    @RestController
    public static class LegislativeProposals implements QueriesApi.LegislativeProposals {
        private final LegislativeProposalsService service;

        public LegislativeProposals(LegislativeProposalsService service) {
            this.service = service;
        }

        @Override
        public PageResponse<QueriesResponse.LegislativeProposal> listar(QueriesRequest.LegislativeProposals request) {
            return Conversions.pagina(service.listar(QueriesMapper.filtro(request)), QueriesMapper::proposicao);
        }

        @Override
        public QueriesResponse.LegislativeProposalDetail detalhe(int id, String cliente) {
            return QueriesMapper.proposicao(service.detalhe(id, cliente));
        }
    }

    @RestController
    public static class Parties implements QueriesApi.Parties {
        private final PartiesService service;
        private final ReferencesService referencias;

        public Parties(PartiesService service, ReferencesService referencias) {
            this.service = service;
            this.referencias = referencias;
        }

        @Override
        public List<QueriesResponse.Party> listar(Integer legislatura) {
            return service.listar(legislatura != null ? legislatura : referencias.legislaturaAtual()).stream()
                    .map(QueriesMapper::partido).toList();
        }

        @Override
        public QueriesResponse.PartyDetail detalhe(int id, Integer legislatura) {
            return QueriesMapper.partido(service.detalhe(id,
                    legislatura != null ? legislatura : referencias.legislaturaAtual()));
        }
    }

    @RestController
    public static class LegislativeBodies implements QueriesApi.LegislativeBodies {
        private final LegislativeBodiesService service;
        private final DefaultPeriods padrao;

        public LegislativeBodies(LegislativeBodiesService service, DefaultPeriods padrao) {
            this.service = service;
            this.padrao = padrao;
        }

        @Override
        public PageResponse<QueriesResponse.LegislativeBody> listar(QueriesRequest.LegislativeBodies request) {
            return Conversions.pagina(service.listar(QueriesMapper.filtro(request)), QueriesMapper::orgao);
        }

        @Override
        public QueriesResponse.LegislativeBodyDetail detalhe(int id, Integer ano) {
            return QueriesMapper.orgao(service.detalhe(id, ano != null ? ano : padrao.anoEventos()));
        }

        @Override
        public PageResponse<QueriesResponse.LegislativeEvent> eventos(QueriesRequest.LegislativeEvents request) {
            return Conversions.pagina(service.eventos(QueriesMapper.filtro(request, padrao.inicioAgenda())),
                    QueriesMapper::evento);
        }
    }

    @RestController
    public static class ParliamentaryFronts implements QueriesApi.ParliamentaryFronts {
        private final ParliamentaryFrontsService service;
        private final ReferencesService referencias;

        public ParliamentaryFronts(ParliamentaryFrontsService service, ReferencesService referencias) {
            this.service = service;
            this.referencias = referencias;
        }

        @Override
        public PageResponse<QueriesResponse.ParliamentaryFront> listar(QueriesRequest.ParliamentaryFronts request) {
            return Conversions.pagina(service.listar(QueriesMapper.filtro(request, referencias.legislaturaAtual())),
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
        private final ReferencesService referencias;
        private final DefaultPeriods padrao;

        public Analyses(AnalysisService service, ReferencesService referencias, DefaultPeriods padrao) {
            this.service = service;
            this.referencias = referencias;
            this.padrao = padrao;
        }

        @Override
        public QueriesResponse.ProximityMap proximidade(Integer legislatura) {
            return QueriesMapper.mapa(service.mapaProximidade(
                    legislatura != null ? legislatura : referencias.legislaturaAtual()));
        }

        @Override
        public List<QueriesResponse.Overlap> frentes(Integer legislatura, int minimoMembros, int limite) {
            return service.sobreposicaoFrentes(legislatura != null ? legislatura : referencias.legislaturaAtual(),
                    minimoMembros, limite).stream().map(QueriesMapper::sobreposicao).toList();
        }

        @Override
        public QueriesResponse.OutlierLab outliers(Integer ano, Integer categoria, String metodo, Double parametro,
                                                              String escala) {
            return QueriesMapper.outliers(service.outliers(ano != null ? ano : padrao.anoDespesas(), categoriaConhecida(categoria),
                    QueriesMapper.criterio(metodo, parametro, escala)));
        }

        /**
         * Category fora da lista de referência vira null (sem histograma), como um parâmetro desconhecido em
         * /outliers: assim cada id inventado não vira uma entrada nova no cache do laboratório.
         */
        private Integer categoriaConhecida(Integer categoria) {
            if (categoria == null) return null;
            String id = String.valueOf(categoria);
            boolean conhecida = referencias.referencias(referencias.legislaturaAtual()).categoriasDespesa().stream()
                    .anyMatch(c -> id.equals(c.id()));
            return conhecida ? categoria : null;
        }

        @Override
        public PageResponse<QueriesResponse.UnusualEntry> lancamentosIncomuns(
                Integer ano, Integer categoria, String metodo, Double parametro, String escala, String ordem,
                Integer pagina, Integer itens) {
            return Conversions.pagina(service.lancamentosIncomuns(new ListUnusualEntriesUsecase.Input(
                            ano != null ? ano : padrao.anoDespesas(), categoriaConhecida(categoria),
                            QueriesMapper.criterio(metodo, parametro, escala), ordem, Pagination.pagina(pagina), Pagination.itens(itens))),
                    QueriesMapper::lancamentoIncomum);
        }

        @Override
        public List<QueriesResponse.Bottleneck> gargalos(Integer ano, List<String> tipo, int minimoPassagens) {
            return service.gargalos(ano != null ? ano : padrao.anoTramitacoes(), tipo == null ? List.of() : tipo,
                    minimoPassagens).stream().map(QueriesMapper::gargalo).toList();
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
        public QueriesResponse.References referencias(Integer legislatura) {
            int atual = service.legislaturaAtual();
            return QueriesMapper.referencias(service.referencias(legislatura != null ? legislatura : atual), atual);
        }

        @Override
        public QueriesResponse.Search buscar(String q, int limite) {
            return QueriesMapper.busca(q, service.pesquisar(q, limite));
        }

        @Override
        public QueriesResponse.DataStatus situacaoDados() {
            return QueriesMapper.situacao(service.situacaoDados());
        }

        @Override
        public QueriesResponse.SourceStatus situacaoFonte() {
            return QueriesMapper.fonte(fonte.situacao());
        }

        @Override
        public QueriesResponse.Visits visitas() {
            return QueriesMapper.visitas(visitas.consultar(Dates.hoje()));
        }

        @Override
        public QueriesResponse.PublicStats publico() {
            return QueriesMapper.publico(contas.publico(Dates.hoje()));
        }
    }
}
