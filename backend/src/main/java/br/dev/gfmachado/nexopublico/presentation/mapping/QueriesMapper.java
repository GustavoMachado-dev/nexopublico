package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.QueryPublicUsageUsecase;
import br.dev.gfmachado.nexopublico.core.rule.PublishedGroups;
import br.dev.gfmachado.nexopublico.application.dto.consulta.AnalyzedVotingEventDTO;
import br.dev.gfmachado.nexopublico.application.dto.VisitsResultDTO;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import br.dev.gfmachado.nexopublico.core.model.Visits;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.rule.OutlierDetection;
import br.dev.gfmachado.nexopublico.core.rule.DefaultPeriod;
import br.dev.gfmachado.nexopublico.core.model.consulta.ParliamentaryFrontQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.SpendingQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartyQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.LegislativeProposalQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotingEventQueries;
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

import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.diasDesde;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.indicador;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.reais;

/** Requests ↔ filtros e modelos de consulta ↔ respostas das demais consultas públicas. */
public final class QueriesMapper {

    static final int INTERVALO_MAXIMO_DIAS = 366;

    private QueriesMapper() {}

    // ---------------------------------------------------------------- gastos

    public static SpendingQueries.Filter filtro(QueriesRequest.Spending r, int anoPadrao) {
        return new SpendingQueries.Filter(r.ano() != null ? r.ano() : anoPadrao, r.mes(), r.partido(), r.uf(),
                r.categoria());
    }

    public static SpendingQueries.SupplierFilter filtro(QueriesRequest.Suppliers r, int anoPadrao) {
        return new SpendingQueries.SupplierFilter(r.ano() != null ? r.ano() : anoPadrao, r.busca(), r.categoria(),
                Pagination.pagina(r.pagina()), Pagination.itens(r.itens()));
    }

    public static QueriesResponse.SpendingOverview panorama(SpendingQueries.Filter f, SpendingQueries.Overview p) {
        return new QueriesResponse.SpendingOverview(f.ano(), f.mes(), reais(p.total()), p.lancamentos(), p.deputados(),
                media(p.total(), p.deputados()),
                p.serieMensal().stream().map(QueriesMapper::valorMes).toList(),
                p.porCategoria().stream().map(QueriesMapper::categoria).toList(),
                p.maioresDeputados().stream().map(QueriesMapper::gastoDeputado).toList(),
                p.porPartido().stream().map(g -> new QueriesResponse.PartySpending(g.sigla(), reais(g.total()),
                        g.deputados(), media(g.total(), g.deputados()))).toList(),
                p.porDeputado().stream().map(QueriesMapper::gastoDeputado).toList(),
                p.porUf().stream().map(g -> new QueriesResponse.StateSpending(g.uf(), reais(g.total()), g.deputados(),
                        media(g.total(), g.deputados()))).toList());
    }

    public static QueriesResponse.Supplier fornecedor(SpendingQueries.Supplier f) {
        return new QueriesResponse.Supplier(f.id(), f.nome(), f.cnpjCpf(), reais(f.total()), f.lancamentos(),
                f.deputados());
    }

    public static QueriesResponse.SupplierDetail fornecedor(SpendingQueries.SupplierDetail f) {
        return new QueriesResponse.SupplierDetail(f.id(), f.nome(), f.cnpjCpf(), f.ano(), reais(f.total()),
                f.lancamentos(), f.porDeputado().stream().map(QueriesMapper::gastoDeputado).toList(),
                f.serieMensal().stream().map(QueriesMapper::valorMes).toList(),
                f.porCategoria().stream().map(QueriesMapper::categoria).toList());
    }

    private static QueriesResponse.MonthValue valorMes(SpendingQueries.MonthValue v) {
        return new QueriesResponse.MonthValue(v.mes(), reais(v.total()));
    }

    private static QueriesResponse.Category categoria(CategorySpending c) {
        return new QueriesResponse.Category(c.tipoDespesaId(), c.categoria(), reais(c.totalLiquido()), c.lancamentos());
    }

    private static QueriesResponse.DeputySpending gastoDeputado(SpendingQueries.DeputySpending g) {
        return new QueriesResponse.DeputySpending(new Common.DeputyRef(g.id(), g.nome(), g.partido(), g.uf()),
                reais(g.total()), g.lancamentos());
    }

    private static BigDecimal media(long totalCentavos, int quantidade) {
        return quantidade == 0 ? null : reais(totalCentavos).divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.HALF_UP);
    }

    // ---------------------------------------------------------------- votações

    /**
     * @param fimPadrao Fim quando a requisição não informa: a votação mais recente da base (DefaultPeriod). Sem
     *                  início, a janela é de {@link DefaultPeriod#DIAS_VOTACOES} dias, ou de
     *                  {@link DefaultPeriod#DIAS_BUSCA} com busca por texto ou proposição.
     */
    public static VotingEventQueries.Filter filtro(QueriesRequest.VotingEvents r, LocalDate fimPadrao) {
        LocalDate fim = r.dataFim() != null ? r.dataFim() : fimPadrao;
        boolean busca = (r.busca() != null && !r.busca().isBlank()) || r.proposicao() != null;
        LocalDate inicio = r.dataInicio() != null ? r.dataInicio()
                : fim.minusDays(busca ? DefaultPeriod.DIAS_BUSCA : DefaultPeriod.DIAS_VOTACOES);
        validarIntervalo(inicio, fim);
        return new VotingEventQueries.Filter(inicio, fim, r.orgao(), VotingOutcome.doParametro(r.resultado()), r.nominal(),
                Boolean.TRUE.equals(r.apertadas()), r.proposicao(), r.busca(), Pagination.pagina(r.pagina()),
                Pagination.itens(r.itens()));
    }

    public static QueriesResponse.VotingEvent votacao(VotingEventQueries.Listing v) {
        return new QueriesResponse.VotingEvent(v.id(), v.data(), v.orgao(), v.descricao(),
                Conversions.proposicao(v.proposicao()), v.aprovada(), Conversions.resultado(v.aprovada(), v.descricao()),
                new QueriesResponse.VoteTally(v.sim(), v.nao(), v.outros()), v.nominal());
    }

    public static QueriesResponse.VotingEventDetail votacao(AnalyzedVotingEventDTO a) {
        VotingEventQueries.Detail d = a.detalhe();
        return new QueriesResponse.VotingEventDetail(d.id(), d.data(), d.registro(), Conversions.orgao(d.orgao()),
                d.eventoId(), d.descricao(), d.aprovada(), Conversions.resultado(d.aprovada(), d.descricao()),
                new QueriesResponse.VoteTally(d.sim(), d.nao(), d.outros()),
                d.nominal(), Conversions.proposicao(d.objeto()),
                d.afetadas().stream().map(Conversions::proposicao).toList(),
                d.orientacoes().stream().map(o -> new QueriesResponse.VotingGuidance(o.bancada(), o.orientacao())).toList(),
                d.partidos().stream().map(p -> new QueriesResponse.PartyInVotingEvent(p.sigla(), p.sim(), p.nao(),
                        p.abstencao(), p.obstrucao(), p.orientacao(), a.coesao().get(p.sigla()))).toList(),
                d.votos().stream().map(QueriesMapper::votoIndividual).toList(),
                a.dissidentes().stream().map(QueriesMapper::votoIndividual).toList());
    }

    private static QueriesResponse.IndividualVote votoIndividual(VotingEventQueries.IndividualVote v) {
        return new QueriesResponse.IndividualVote(new Common.DeputyRef(v.deputadoId(), v.nome(), v.partido(), v.uf()),
                v.voto());
    }

    // ---------------------------------------------------------------- proposições

    public static LegislativeProposalQueries.Filter filtro(QueriesRequest.LegislativeProposals r) {
        if (r.apresentacaoInicio() != null && r.apresentacaoFim() != null
                && r.apresentacaoFim().isBefore(r.apresentacaoInicio())) {
            throw new InvalidParameterException("apresentacaoFim", "deve ser igual ou posterior a apresentacaoInicio");
        }
        LegislativeProposalQueries.SortOrder ordem = switch (r.ordenarPor() == null ? "" : r.ordenarPor()) {
            case "relevancia" -> LegislativeProposalQueries.SortOrder.RELEVANCIA;
            case "apresentacao" -> LegislativeProposalQueries.SortOrder.APRESENTACAO;
            case "ultimaTramitacao" -> LegislativeProposalQueries.SortOrder.ULTIMA_TRAMITACAO;
            default -> r.q() == null || r.q().isBlank() ? LegislativeProposalQueries.SortOrder.APRESENTACAO
                    : LegislativeProposalQueries.SortOrder.RELEVANCIA;
        };
        return new LegislativeProposalQueries.Filter(r.q(), r.tipo(), r.ano(), r.numero(), r.autor(), r.partidoAutor(),
                r.tema(), r.situacao(), r.orgao(), r.paradaHaDias(), r.apresentacaoInicio(), r.apresentacaoFim(), ordem,
                Pagination.pagina(r.pagina()), Pagination.itens(r.itens()));
    }

    public static QueriesResponse.LegislativeProposal proposicao(LegislativeProposalQueries.Listing p) {
        return new QueriesResponse.LegislativeProposal(p.id(), p.titulo(), p.tipo(), p.ementa(), p.apresentacao(),
                p.situacao(), p.orgaoAtual(), p.ultimaTramitacao(), diasDesde(p.ultimaTramitacao()), p.primeiroAutor());
    }

    public static QueriesResponse.LegislativeProposalDetail proposicao(LegislativeProposalQueries.Detail d) {
        List<String> palavras = d.keywords() == null ? List.of()
                : Arrays.stream(d.keywords().split("[,;]")).map(String::strip).filter(s -> !s.isEmpty()).toList();
        return new QueriesResponse.LegislativeProposalDetail(d.id(), d.titulo(), d.siglaTipo(), d.tipo(), d.numero(), d.ano(),
                d.ementa(), palavras, d.apresentacao(), d.situacao(), Conversions.orgao(d.orgaoAtual()),
                Conversions.deputado(d.relator()), d.regime(), d.despacho(), d.ultimaTramitacao(),
                diasDesde(d.ultimaTramitacao()), d.urlInteiroTeor(), Conversions.proposicao(d.principal()),
                d.apensadas(),
                d.autores().stream().map(a -> new QueriesResponse.Author(a.nome(), a.deputadoId(), a.tipo(),
                        a.proponente())).toList(),
                d.temas(),
                d.tramitacoes().stream().map(t -> new QueriesResponse.ProcessingStep(t.sequencia(), t.dataHora(),
                        t.orgao(), t.tipo(), t.situacao(), t.despacho())).toList(),
                d.votacoes().stream().map(v -> new Common.VotingEventRef(v.id(), v.data(), v.orgao(), v.descricao(),
                        v.aprovada(), Conversions.resultado(v.aprovada(), v.descricao()))).toList());
    }

    // ---------------------------------------------------------------- partidos

    public static QueriesResponse.Party partido(PartyQueries.Listing p) {
        return new QueriesResponse.Party(p.id(), p.sigla(), p.nome(), p.bancada(), p.coesaoMedia(),
                indicador(p.alinhadasGoverno(), p.votacoesComparadas()), reais(p.gastoTotal()),
                media(p.gastoTotal(), p.deputadosComGasto()));
    }

    public static QueriesResponse.PartyDetail partido(PartyQueries.Detail d) {
        String sigla = d.resumo().sigla();
        return new QueriesResponse.PartyDetail(partido(d.resumo()), d.numeroEleitoral(), d.urlLogo(),
                d.legislatura(),
                d.membros().stream().map(m -> new QueriesResponse.Member(
                        new Common.DeputyRef(m.deputadoId(), m.nome(), sigla, m.uf()), m.situacao())).toList(),
                d.entradas().stream().map(QueriesMapper::migracao).toList(),
                d.saidas().stream().map(QueriesMapper::migracao).toList(),
                d.bancadaNoTempo().stream().map(b -> new QueriesResponse.CaucusMonth(b.mes(), b.deputados())).toList());
    }

    private static QueriesResponse.Migration migracao(PartyQueries.Migration m) {
        return new QueriesResponse.Migration(new Common.DeputyRef(m.deputadoId(), m.nome(), null, null),
                m.outroPartido(), m.data());
    }

    // ---------------------------------------------------------------- órgãos e agenda

    public static LegislativeBodyQueries.Filter filtro(QueriesRequest.LegislativeBodies r) {
        return new LegislativeBodyQueries.Filter(r.busca(), r.tipo(), r.ativos() == null || r.ativos(),
                Pagination.pagina(r.pagina()), Pagination.itens(r.itens()));
    }

    /** @param inicioPadrao Início quando a requisição não informa (DefaultPeriod.inicioAgenda). */
    public static LegislativeBodyQueries.LegislativeEventFilter filtro(QueriesRequest.LegislativeEvents r, LocalDate inicioPadrao) {
        LocalDate inicio = r.dataInicio() != null ? r.dataInicio() : inicioPadrao;
        LocalDate fim = r.dataFim() != null ? r.dataFim() : inicio.plusDays(DefaultPeriod.DIAS_AGENDA);
        validarIntervalo(inicio, fim);
        return new LegislativeBodyQueries.LegislativeEventFilter(inicio, fim, r.orgao(), r.tipo(), r.situacao(),
                Pagination.pagina(r.pagina()), Pagination.itens(r.itens()));
    }

    public static QueriesResponse.LegislativeBody orgao(LegislativeBodyQueries.Listing o) {
        return new QueriesResponse.LegislativeBody(o.id(), o.sigla(), o.nome(), o.tipo(), o.situacao(), o.membrosAtuais());
    }

    public static QueriesResponse.LegislativeBodyDetail orgao(LegislativeBodyQueries.Detail d) {
        return new QueriesResponse.LegislativeBodyDetail(d.id(), d.sigla(), d.nome(), d.apelido(), d.tipo(), d.situacao(),
                d.casa(), d.sala(), d.ano(),
                d.membros().stream().map(m -> new QueriesResponse.BodyMembership(
                        new Common.DeputyRef(m.deputadoId(), m.nome(), m.partido(), m.uf()), m.cargo(), m.inicio())).toList(),
                d.reunioesRealizadas(), d.reunioesCanceladas(), d.presencaMedia(), d.proposicoesAguardando(),
                d.maisParadas().stream().map(p -> new QueriesResponse.StalledProposal(
                        new Common.LegislativeProposalRef(p.id(), p.titulo(), p.ementa()), p.desde(), p.dias())).toList());
    }

    public static QueriesResponse.LegislativeEvent evento(LegislativeBodyQueries.LegislativeEvent e) {
        return new QueriesResponse.LegislativeEvent(e.id(), e.inicio(), e.fim(), e.tipo(), e.situacao(), e.descricao(),
                e.local(), e.orgaos(), e.urlPauta());
    }

    // ---------------------------------------------------------------- frentes

    public static ParliamentaryFrontQueries.Filter filtro(QueriesRequest.ParliamentaryFronts r, int legislaturaPadrao) {
        return new ParliamentaryFrontQueries.Filter(r.legislatura() != null ? r.legislatura() : legislaturaPadrao, r.busca(),
                Pagination.pagina(r.pagina()), Pagination.itens(r.itens()));
    }

    public static QueriesResponse.ParliamentaryFront frente(ParliamentaryFrontQueries.Listing f) {
        return new QueriesResponse.ParliamentaryFront(f.id(), f.titulo(), f.legislatura(), f.coordenador(), f.membros());
    }

    public static QueriesResponse.ParliamentaryFrontDetail frente(ParliamentaryFrontQueries.Detail d) {
        return new QueriesResponse.ParliamentaryFrontDetail(d.id(), d.titulo(), d.legislatura(), d.criacao(), d.telefone(),
                d.situacao(), d.urlDocumento(), Conversions.deputado(d.coordenador()),
                d.membros().stream().map(m -> new QueriesResponse.FrontMembership(
                        new Common.DeputyRef(m.deputadoId(), m.nome(), m.partido(), m.uf()), m.titulo())).toList(),
                d.porPartido().stream().map(c -> new QueriesResponse.PartyCount(c.sigla(), c.membros())).toList());
    }

    // ---------------------------------------------------------------- análises

    public static QueriesResponse.ProximityMap mapa(AnalysisQueries.ProximityMap m) {
        return new QueriesResponse.ProximityMap(m.legislatura(), m.votacoes(), m.deputados(),
                m.varianciaExplicada(), m.varianciaX(), m.varianciaY(),
                m.pontos().stream().map(p -> new QueriesResponse.Point(
                        new Common.DeputyRef(p.id(), p.nome(), p.partido(), p.uf()), p.x(), p.y(), p.votacoes(),
                        Arrays.stream(p.grupos()).boxed().toList())).toList(),
                m.agrupamentos().stream().map(a -> new QueriesResponse.Clustering(a.k(), a.silhueta(),
                        a.grupos().stream().map(g -> new QueriesResponse.Group(g.indice(), g.deputados(),
                                new Common.DeputyRef(g.medoideId(), g.medoideNome(), null, null),
                                Arrays.stream(g.concordancia()).mapToObj(QueriesMapper::semNaN).toList())).toList()))
                        .toList(),
                m.silhuetas().stream().map(s -> new QueriesResponse.Silhouette(s.k(), s.valor())).toList(),
                m.kSugerido(),
                m.partidos().stream().map(p -> new QueriesResponse.PartyAgreement(p.partido(), p.deputados(),
                        semNaN(p.concordanciaInterna()))).toList());
    }

    /** JSON não tem NaN: concordância sem pares para medir vira null. */
    private static Double semNaN(double v) {
        return Double.isNaN(v) ? null : v;
    }

    public static QueriesResponse.Visits visitas(VisitsResultDTO r) {
        Visits v = r.contagens();
        OriginsAndAccesses o = r.origens();
        var origens = new QueriesResponse.VisitOrigins(o.inicio(), o.fim(), o.minimoPorOrigem(),
                o.origens().stream().map(x -> new QueriesResponse.VisitOrigin(x.tipo(), x.origem(), x.visitas())).toList(),
                o.acessos().stream().map(x -> new QueriesResponse.FileAccess(x.tipo(), x.detalhe(), x.requisicoes())).toList());
        return new QueriesResponse.Visits(periodo(v.hoje()), periodo(v.semana()), periodo(v.mes()), periodo(v.ano()),
                periodo(v.total()), v.desde(), origens);
    }

    private static QueriesResponse.VisitsPeriod periodo(Visits.DatePeriod p) {
        return new QueriesResponse.VisitsPeriod(p.inicio(), p.visitas(), p.paginas());
    }

    public static QueriesResponse.SourceStatus fonte(ReferenceQueries.SourceStatus f) {
        return new QueriesResponse.SourceStatus(alvo(f.api()), alvo(f.arquivos()), f.dadosAtualizadosEm(),
                f.recusas().stream().map(QueriesMapper::pendencia).toList(),
                f.avisos().stream().map(QueriesMapper::pendencia).toList());
    }

    private static QueriesResponse.TargetState alvo(ReferenceQueries.TargetState a) {
        return new QueriesResponse.TargetState(a.estado(), a.desde(), a.verificadoEm(), a.latenciaMs(), a.detalhe(),
                a.respondeuEm(), a.publicadoEm());
    }

    private static QueriesResponse.PendingItem pendencia(ReferenceQueries.PendingItem p) {
        return new QueriesResponse.PendingItem(p.recurso(), p.referencia(), p.quando(), p.motivo(), p.mensagem(),
                p.ultimaBoaEm());
    }

    /** Pairâmetros aceitos por método: listas fixas, para o cache do laboratório não crescer sem limite. */
    static final Map<OutlierDetection.DetectionMethod, List<Double>> PARAMETROS_OUTLIERS = Map.of(
            OutlierDetection.DetectionMethod.MAD, List.of(2.5, 3.0, 3.5, 5.0),
            OutlierDetection.DetectionMethod.IQR, List.of(1.5, 3.0),
            OutlierDetection.DetectionMethod.PERCENTIL, List.of(95.0, 99.0, 99.5, 99.9));
    private static final Map<OutlierDetection.DetectionMethod, Double> PARAMETRO_PADRAO = Map.of(
            OutlierDetection.DetectionMethod.MAD, 3.5, OutlierDetection.DetectionMethod.IQR, 1.5, OutlierDetection.DetectionMethod.PERCENTIL, 99.0);

    public static OutlierDetection.Criterion criterio(String metodo, Double parametro, String escala) {
        OutlierDetection.DetectionMethod m = enumOuErro(OutlierDetection.DetectionMethod.class, "metodo", metodo);
        OutlierDetection.Scale e = enumOuErro(OutlierDetection.Scale.class, "escala", escala);
        double p = parametro != null ? parametro : PARAMETRO_PADRAO.get(m);
        if (!PARAMETROS_OUTLIERS.get(m).contains(p)) {
            throw new InvalidParameterException("parametro", "para " + m + ", use um de " + PARAMETROS_OUTLIERS.get(m));
        }
        return new OutlierDetection.Criterion(m, p, e);
    }

    private static <E extends Enum<E>> E enumOuErro(Class<E> tipo, String campo, String valor) {
        try {
            return Enum.valueOf(tipo, valor.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidParameterException(campo, "use um de " + Arrays.toString(tipo.getEnumConstants()));
        }
    }

    public static QueriesResponse.OutlierLab outliers(AnalysisQueries.OutlierLab l) {
        return new QueriesResponse.OutlierLab(l.ano(),
                new QueriesResponse.OutlierCriterion(l.criterio().metodo().name(), l.criterio().parametro(),
                        l.criterio().escala().name()),
                l.categoria(), l.lancamentos(), l.avaliados(), l.acima(), reais(l.valorAcima()),
                l.categorias().stream().map(c -> {
                    OutlierDetection.Summary r = c.resumo();
                    return new QueriesResponse.CategoryOutliers(c.id(), c.nome(), r.quantidade(), reais(r.minimo()),
                            reais(r.q1()), reais(r.mediana()), reais(r.q3()), reais(r.maximo()), reais(r.mad()),
                            reais(r.limite()), r.acima(), reais(r.valorAcima()),
                            r.observacao() == null ? null : r.observacao().name());
                }).toList(),
                l.histograma().stream().map(f -> new QueriesResponse.HistogramBin(reais(f.inicio()), reais(f.fim()),
                        f.total(), f.acima())).toList());
    }

    public static QueriesResponse.UnusualEntry lancamentoIncomum(SpendingQueries.UnusualEntry l) {
        return new QueriesResponse.UnusualEntry(new Common.DeputyRef(l.deputadoId(), l.deputado(), l.partido(), l.uf()),
                l.categoriaId(), l.categoria(), l.fornecedorId(), l.fornecedor(), l.cnpjCpf(), l.data(), l.numDocumento(),
                reais(l.valor()), reais(l.limite()), reais(l.mediana()), razao(l.valor(), l.limite()),
                razao(l.valor(), l.mediana()), l.urlDocumento());
    }

    private static double razao(long valor, long base) {
        return base <= 0 ? 0 : Math.round(valor * 100.0 / base) / 100.0;
    }

    public static QueriesResponse.Overlap sobreposicao(AnalysisQueries.Overlap s) {
        return new QueriesResponse.Overlap(new Common.ParliamentaryFrontRef(s.a().id(), s.a().titulo()),
                new Common.ParliamentaryFrontRef(s.b().id(), s.b().titulo()), s.jaccard(), s.emComum(), s.membrosA(), s.membrosB());
    }

    public static QueriesResponse.Bottleneck gargalo(AnalysisQueries.Bottleneck g) {
        return new QueriesResponse.Bottleneck(new Common.LegislativeBodyRef(g.orgaoId(), g.sigla(), g.nome()), g.passagens(),
                g.medianaDias(), g.p90Dias(), g.paradasAgora());
    }

    // ---------------------------------------------------------------- referências

    public static QueriesResponse.References referencias(ReferenceQueries.References r, int legislaturaAtual) {
        return new QueriesResponse.References(
                r.legislaturas().stream().map(l -> new QueriesResponse.LegislativeTerm(l.id(), l.dataInicio(), l.dataFim())).toList(),
                legislaturaAtual,
                r.ufs().stream().map(Conversions::item).toList(), r.partidos().stream().map(Conversions::item).toList(),
                r.temas().stream().map(Conversions::item).toList(),
                r.categoriasDespesa().stream().map(Conversions::item).toList(),
                r.tiposProposicao().stream().map(Conversions::item).toList(),
                r.situacoesProposicao().stream().map(Conversions::item).toList(),
                r.tiposEvento().stream().map(Conversions::item).toList(),
                r.orgaos().stream().map(Conversions::item).toList());
    }

    public static QueriesResponse.Search busca(String texto, ReferenceQueries.GlobalSearch b) {
        return new QueriesResponse.Search(texto, b.deputados().stream().map(Conversions::item).toList(),
                b.proposicoes().stream().map(Conversions::item).toList(), b.partidos().stream().map(Conversions::item).toList(),
                b.orgaos().stream().map(Conversions::item).toList(), b.frentes().stream().map(Conversions::item).toList(),
                b.fornecedores().stream().map(Conversions::item).toList());
    }

    public static QueriesResponse.DataStatus situacao(ReferenceQueries.DataStatus s) {
        ReferenceQueries.Totals t = s.totais();
        return new QueriesResponse.DataStatus(
                s.cargas().stream().map(c -> new QueriesResponse.LatestDataLoad(c.recurso(), c.referencia(),
                        c.concluidaEm(), c.linhas(), c.cargaId(), c.origem(), c.sha256())).toList(),
                new QueriesResponse.Totals(t.deputados(), t.proposicoes(), t.votacoes(), t.votos(), t.despesas(), t.eventos()),
                new QueriesResponse.DatabaseDates(s.datas().ultimaVotacao(), s.datas().ultimoEvento(), s.datas().anoDespesas(),
                        s.datas().anoTramitacoes()));
    }

    public static QueriesResponse.DataLoad carga(ReferenceQueries.DataLoad c) {
        return new QueriesResponse.DataLoad(c.id(), c.fonte(), c.recurso(), c.origem(), c.status(), c.iniciadaEm(),
                c.concluidaEm(), c.linhasLidas(), c.linhasGravadas(), c.erro());
    }

    // ----------------------------------------------------------------

    static void validarIntervalo(LocalDate inicio, LocalDate fim) {
        if (fim.isBefore(inicio)) throw new InvalidParameterException("dataFim", "deve ser igual ou posterior a dataInicio");
        if (ChronoUnit.DAYS.between(inicio, fim) > INTERVALO_MAXIMO_DIAS) {
            throw new InvalidParameterException("dataInicio", "o intervalo pode ter no máximo 1 ano");
        }
    }

    public static QueriesResponse.PublicStats publico(QueryPublicUsageUsecase.PublicStats p) {
        return new QueriesResponse.PublicStats(p.total(), grupos(p.porUf()), grupos(p.porFaixa()), grupos(p.porPerfil()),
                p.uso().stream().map(u -> new QueriesResponse.PublicUsage(u.acao().name(), u.contas(), grupos(u.porUf()),
                        grupos(u.porFaixa()), grupos(u.porPerfil()))).toList());
    }

    private static List<QueriesResponse.PublicGroup> grupos(List<PublishedGroups.Group> grupos) {
        return grupos.stream().map(g -> new QueriesResponse.PublicGroup(g.chave(), g.contas())).toList();
    }
}
