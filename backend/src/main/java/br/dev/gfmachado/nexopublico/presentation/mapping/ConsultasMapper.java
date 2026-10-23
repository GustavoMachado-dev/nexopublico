package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.usecases.cases.contas.ConsultarPublicoUsecase;
import br.dev.gfmachado.nexopublico.core.rule.GruposPublicados;
import br.dev.gfmachado.nexopublico.application.dto.consulta.VotacaoAnalisadaDTO;
import br.dev.gfmachado.nexopublico.application.dto.VisitasResultadoDTO;
import br.dev.gfmachado.nexopublico.core.model.GastoCategoria;
import br.dev.gfmachado.nexopublico.core.model.OrigensEAcessos;
import br.dev.gfmachado.nexopublico.core.model.ResultadoVotacao;
import br.dev.gfmachado.nexopublico.core.model.Visitas;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.rule.DeteccaoOutliers;
import br.dev.gfmachado.nexopublico.core.rule.PeriodoPadrao;
import br.dev.gfmachado.nexopublico.core.model.consulta.FrentesConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.GastosConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.OrgaosConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.PartidosConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.ProposicoesConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.VotacoesConsulta;
import br.dev.gfmachado.nexopublico.presentation.request.ConsultasRequest;
import br.dev.gfmachado.nexopublico.presentation.response.Comum;
import br.dev.gfmachado.nexopublico.presentation.response.ConsultasResponse;
import br.dev.gfmachado.nexopublico.presentation.validation.ParametroInvalidoException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes.diasDesde;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes.indicador;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes.reais;

/** Requests ↔ filtros e modelos de consulta ↔ respostas das demais consultas públicas. */
public final class ConsultasMapper {

    static final int INTERVALO_MAXIMO_DIAS = 366;

    private ConsultasMapper() {}

    // ---------------------------------------------------------------- gastos

    public static GastosConsulta.Filtro filtro(ConsultasRequest.Gastos r, int anoPadrao) {
        return new GastosConsulta.Filtro(r.ano() != null ? r.ano() : anoPadrao, r.mes(), r.partido(), r.uf(),
                r.categoria());
    }

    public static GastosConsulta.FiltroFornecedores filtro(ConsultasRequest.Fornecedores r, int anoPadrao) {
        return new GastosConsulta.FiltroFornecedores(r.ano() != null ? r.ano() : anoPadrao, r.busca(), r.categoria(),
                Paginacao.pagina(r.pagina()), Paginacao.itens(r.itens()));
    }

    public static ConsultasResponse.PanoramaGastos panorama(GastosConsulta.Filtro f, GastosConsulta.Panorama p) {
        return new ConsultasResponse.PanoramaGastos(f.ano(), f.mes(), reais(p.total()), p.lancamentos(), p.deputados(),
                media(p.total(), p.deputados()),
                p.serieMensal().stream().map(ConsultasMapper::valorMes).toList(),
                p.porCategoria().stream().map(ConsultasMapper::categoria).toList(),
                p.maioresDeputados().stream().map(ConsultasMapper::gastoDeputado).toList(),
                p.porPartido().stream().map(g -> new ConsultasResponse.GastoPartido(g.sigla(), reais(g.total()),
                        g.deputados(), media(g.total(), g.deputados()))).toList(),
                p.porDeputado().stream().map(ConsultasMapper::gastoDeputado).toList(),
                p.porUf().stream().map(g -> new ConsultasResponse.GastoUf(g.uf(), reais(g.total()), g.deputados(),
                        media(g.total(), g.deputados()))).toList());
    }

    public static ConsultasResponse.Fornecedor fornecedor(GastosConsulta.Fornecedor f) {
        return new ConsultasResponse.Fornecedor(f.id(), f.nome(), f.cnpjCpf(), reais(f.total()), f.lancamentos(),
                f.deputados());
    }

    public static ConsultasResponse.FornecedorDetalhe fornecedor(GastosConsulta.FornecedorDetalhe f) {
        return new ConsultasResponse.FornecedorDetalhe(f.id(), f.nome(), f.cnpjCpf(), f.ano(), reais(f.total()),
                f.lancamentos(), f.porDeputado().stream().map(ConsultasMapper::gastoDeputado).toList(),
                f.serieMensal().stream().map(ConsultasMapper::valorMes).toList(),
                f.porCategoria().stream().map(ConsultasMapper::categoria).toList());
    }

    private static ConsultasResponse.ValorMes valorMes(GastosConsulta.ValorMes v) {
        return new ConsultasResponse.ValorMes(v.mes(), reais(v.total()));
    }

    private static ConsultasResponse.Categoria categoria(GastoCategoria c) {
        return new ConsultasResponse.Categoria(c.tipoDespesaId(), c.categoria(), reais(c.totalLiquido()), c.lancamentos());
    }

    private static ConsultasResponse.GastoDeputado gastoDeputado(GastosConsulta.GastoDeputado g) {
        return new ConsultasResponse.GastoDeputado(new Comum.DeputadoRef(g.id(), g.nome(), g.partido(), g.uf()),
                reais(g.total()), g.lancamentos());
    }

    private static BigDecimal media(long totalCentavos, int quantidade) {
        return quantidade == 0 ? null : reais(totalCentavos).divide(BigDecimal.valueOf(quantidade), 2, RoundingMode.HALF_UP);
    }

    // ---------------------------------------------------------------- votações

    /**
     * @param fimPadrao Fim quando a requisição não informa: a votação mais recente da base (PeriodoPadrao). Sem
     *                  início, a janela é de {@link PeriodoPadrao#DIAS_VOTACOES} dias, ou de
     *                  {@link PeriodoPadrao#DIAS_BUSCA} com busca por texto ou proposição.
     */
    public static VotacoesConsulta.Filtro filtro(ConsultasRequest.Votacoes r, LocalDate fimPadrao) {
        LocalDate fim = r.dataFim() != null ? r.dataFim() : fimPadrao;
        boolean busca = (r.busca() != null && !r.busca().isBlank()) || r.proposicao() != null;
        LocalDate inicio = r.dataInicio() != null ? r.dataInicio()
                : fim.minusDays(busca ? PeriodoPadrao.DIAS_BUSCA : PeriodoPadrao.DIAS_VOTACOES);
        validarIntervalo(inicio, fim);
        return new VotacoesConsulta.Filtro(inicio, fim, r.orgao(), ResultadoVotacao.doParametro(r.resultado()), r.nominal(),
                Boolean.TRUE.equals(r.apertadas()), r.proposicao(), r.busca(), Paginacao.pagina(r.pagina()),
                Paginacao.itens(r.itens()));
    }

    public static ConsultasResponse.Votacao votacao(VotacoesConsulta.Listagem v) {
        return new ConsultasResponse.Votacao(v.id(), v.data(), v.orgao(), v.descricao(),
                Conversoes.proposicao(v.proposicao()), v.aprovada(), Conversoes.resultado(v.aprovada(), v.descricao()),
                new ConsultasResponse.Placar(v.sim(), v.nao(), v.outros()), v.nominal());
    }

    public static ConsultasResponse.VotacaoDetalhe votacao(VotacaoAnalisadaDTO a) {
        VotacoesConsulta.Detalhe d = a.detalhe();
        return new ConsultasResponse.VotacaoDetalhe(d.id(), d.data(), d.registro(), Conversoes.orgao(d.orgao()),
                d.eventoId(), d.descricao(), d.aprovada(), Conversoes.resultado(d.aprovada(), d.descricao()),
                new ConsultasResponse.Placar(d.sim(), d.nao(), d.outros()),
                d.nominal(), Conversoes.proposicao(d.objeto()),
                d.afetadas().stream().map(Conversoes::proposicao).toList(),
                d.orientacoes().stream().map(o -> new ConsultasResponse.Orientacao(o.bancada(), o.orientacao())).toList(),
                d.partidos().stream().map(p -> new ConsultasResponse.PartidoNaVotacao(p.sigla(), p.sim(), p.nao(),
                        p.abstencao(), p.obstrucao(), p.orientacao(), a.coesao().get(p.sigla()))).toList(),
                d.votos().stream().map(ConsultasMapper::votoIndividual).toList(),
                a.dissidentes().stream().map(ConsultasMapper::votoIndividual).toList());
    }

    private static ConsultasResponse.VotoIndividual votoIndividual(VotacoesConsulta.VotoIndividual v) {
        return new ConsultasResponse.VotoIndividual(new Comum.DeputadoRef(v.deputadoId(), v.nome(), v.partido(), v.uf()),
                v.voto());
    }

    // ---------------------------------------------------------------- proposições

    public static ProposicoesConsulta.Filtro filtro(ConsultasRequest.Proposicoes r) {
        if (r.apresentacaoInicio() != null && r.apresentacaoFim() != null
                && r.apresentacaoFim().isBefore(r.apresentacaoInicio())) {
            throw new ParametroInvalidoException("apresentacaoFim", "deve ser igual ou posterior a apresentacaoInicio");
        }
        ProposicoesConsulta.Ordem ordem = switch (r.ordenarPor() == null ? "" : r.ordenarPor()) {
            case "relevancia" -> ProposicoesConsulta.Ordem.RELEVANCIA;
            case "apresentacao" -> ProposicoesConsulta.Ordem.APRESENTACAO;
            case "ultimaTramitacao" -> ProposicoesConsulta.Ordem.ULTIMA_TRAMITACAO;
            default -> r.q() == null || r.q().isBlank() ? ProposicoesConsulta.Ordem.APRESENTACAO
                    : ProposicoesConsulta.Ordem.RELEVANCIA;
        };
        return new ProposicoesConsulta.Filtro(r.q(), r.tipo(), r.ano(), r.numero(), r.autor(), r.partidoAutor(),
                r.tema(), r.situacao(), r.orgao(), r.paradaHaDias(), r.apresentacaoInicio(), r.apresentacaoFim(), ordem,
                Paginacao.pagina(r.pagina()), Paginacao.itens(r.itens()));
    }

    public static ConsultasResponse.Proposicao proposicao(ProposicoesConsulta.Listagem p) {
        return new ConsultasResponse.Proposicao(p.id(), p.titulo(), p.tipo(), p.ementa(), p.apresentacao(),
                p.situacao(), p.orgaoAtual(), p.ultimaTramitacao(), diasDesde(p.ultimaTramitacao()), p.primeiroAutor());
    }

    public static ConsultasResponse.ProposicaoDetalhe proposicao(ProposicoesConsulta.Detalhe d) {
        List<String> palavras = d.keywords() == null ? List.of()
                : Arrays.stream(d.keywords().split("[,;]")).map(String::strip).filter(s -> !s.isEmpty()).toList();
        return new ConsultasResponse.ProposicaoDetalhe(d.id(), d.titulo(), d.siglaTipo(), d.tipo(), d.numero(), d.ano(),
                d.ementa(), palavras, d.apresentacao(), d.situacao(), Conversoes.orgao(d.orgaoAtual()),
                Conversoes.deputado(d.relator()), d.regime(), d.despacho(), d.ultimaTramitacao(),
                diasDesde(d.ultimaTramitacao()), d.urlInteiroTeor(), Conversoes.proposicao(d.principal()),
                d.apensadas(),
                d.autores().stream().map(a -> new ConsultasResponse.Autor(a.nome(), a.deputadoId(), a.tipo(),
                        a.proponente())).toList(),
                d.temas(),
                d.tramitacoes().stream().map(t -> new ConsultasResponse.Tramitacao(t.sequencia(), t.dataHora(),
                        t.orgao(), t.tipo(), t.situacao(), t.despacho())).toList(),
                d.votacoes().stream().map(v -> new Comum.VotacaoRef(v.id(), v.data(), v.orgao(), v.descricao(),
                        v.aprovada(), Conversoes.resultado(v.aprovada(), v.descricao()))).toList());
    }

    // ---------------------------------------------------------------- partidos

    public static ConsultasResponse.Partido partido(PartidosConsulta.Listagem p) {
        return new ConsultasResponse.Partido(p.id(), p.sigla(), p.nome(), p.bancada(), p.coesaoMedia(),
                indicador(p.alinhadasGoverno(), p.votacoesComparadas()), reais(p.gastoTotal()),
                media(p.gastoTotal(), p.deputadosComGasto()));
    }

    public static ConsultasResponse.PartidoDetalhe partido(PartidosConsulta.Detalhe d) {
        String sigla = d.resumo().sigla();
        return new ConsultasResponse.PartidoDetalhe(partido(d.resumo()), d.numeroEleitoral(), d.urlLogo(),
                d.legislatura(),
                d.membros().stream().map(m -> new ConsultasResponse.Membro(
                        new Comum.DeputadoRef(m.deputadoId(), m.nome(), sigla, m.uf()), m.situacao())).toList(),
                d.entradas().stream().map(ConsultasMapper::migracao).toList(),
                d.saidas().stream().map(ConsultasMapper::migracao).toList(),
                d.bancadaNoTempo().stream().map(b -> new ConsultasResponse.BancadaMes(b.mes(), b.deputados())).toList());
    }

    private static ConsultasResponse.Migracao migracao(PartidosConsulta.Migracao m) {
        return new ConsultasResponse.Migracao(new Comum.DeputadoRef(m.deputadoId(), m.nome(), null, null),
                m.outroPartido(), m.data());
    }

    // ---------------------------------------------------------------- órgãos e agenda

    public static OrgaosConsulta.Filtro filtro(ConsultasRequest.Orgaos r) {
        return new OrgaosConsulta.Filtro(r.busca(), r.tipo(), r.ativos() == null || r.ativos(),
                Paginacao.pagina(r.pagina()), Paginacao.itens(r.itens()));
    }

    /** @param inicioPadrao Início quando a requisição não informa (PeriodoPadrao.inicioAgenda). */
    public static OrgaosConsulta.FiltroEventos filtro(ConsultasRequest.Eventos r, LocalDate inicioPadrao) {
        LocalDate inicio = r.dataInicio() != null ? r.dataInicio() : inicioPadrao;
        LocalDate fim = r.dataFim() != null ? r.dataFim() : inicio.plusDays(PeriodoPadrao.DIAS_AGENDA);
        validarIntervalo(inicio, fim);
        return new OrgaosConsulta.FiltroEventos(inicio, fim, r.orgao(), r.tipo(), r.situacao(),
                Paginacao.pagina(r.pagina()), Paginacao.itens(r.itens()));
    }

    public static ConsultasResponse.Orgao orgao(OrgaosConsulta.Listagem o) {
        return new ConsultasResponse.Orgao(o.id(), o.sigla(), o.nome(), o.tipo(), o.situacao(), o.membrosAtuais());
    }

    public static ConsultasResponse.OrgaoDetalhe orgao(OrgaosConsulta.Detalhe d) {
        return new ConsultasResponse.OrgaoDetalhe(d.id(), d.sigla(), d.nome(), d.apelido(), d.tipo(), d.situacao(),
                d.casa(), d.sala(), d.ano(),
                d.membros().stream().map(m -> new ConsultasResponse.MembroOrgao(
                        new Comum.DeputadoRef(m.deputadoId(), m.nome(), m.partido(), m.uf()), m.cargo(), m.inicio())).toList(),
                d.reunioesRealizadas(), d.reunioesCanceladas(), d.presencaMedia(), d.proposicoesAguardando(),
                d.maisParadas().stream().map(p -> new ConsultasResponse.ProposicaoParada(
                        new Comum.ProposicaoRef(p.id(), p.titulo(), p.ementa()), p.desde(), p.dias())).toList());
    }

    public static ConsultasResponse.Evento evento(OrgaosConsulta.Evento e) {
        return new ConsultasResponse.Evento(e.id(), e.inicio(), e.fim(), e.tipo(), e.situacao(), e.descricao(),
                e.local(), e.orgaos(), e.urlPauta());
    }

    // ---------------------------------------------------------------- frentes

    public static FrentesConsulta.Filtro filtro(ConsultasRequest.Frentes r, int legislaturaPadrao) {
        return new FrentesConsulta.Filtro(r.legislatura() != null ? r.legislatura() : legislaturaPadrao, r.busca(),
                Paginacao.pagina(r.pagina()), Paginacao.itens(r.itens()));
    }

    public static ConsultasResponse.Frente frente(FrentesConsulta.Listagem f) {
        return new ConsultasResponse.Frente(f.id(), f.titulo(), f.legislatura(), f.coordenador(), f.membros());
    }

    public static ConsultasResponse.FrenteDetalhe frente(FrentesConsulta.Detalhe d) {
        return new ConsultasResponse.FrenteDetalhe(d.id(), d.titulo(), d.legislatura(), d.criacao(), d.telefone(),
                d.situacao(), d.urlDocumento(), Conversoes.deputado(d.coordenador()),
                d.membros().stream().map(m -> new ConsultasResponse.MembroFrente(
                        new Comum.DeputadoRef(m.deputadoId(), m.nome(), m.partido(), m.uf()), m.titulo())).toList(),
                d.porPartido().stream().map(c -> new ConsultasResponse.ContagemPartido(c.sigla(), c.membros())).toList());
    }

    // ---------------------------------------------------------------- análises

    public static ConsultasResponse.MapaProximidade mapa(AnalisesConsulta.MapaProximidade m) {
        return new ConsultasResponse.MapaProximidade(m.legislatura(), m.votacoes(), m.deputados(),
                m.varianciaExplicada(), m.varianciaX(), m.varianciaY(),
                m.pontos().stream().map(p -> new ConsultasResponse.Ponto(
                        new Comum.DeputadoRef(p.id(), p.nome(), p.partido(), p.uf()), p.x(), p.y(), p.votacoes(),
                        Arrays.stream(p.grupos()).boxed().toList())).toList(),
                m.agrupamentos().stream().map(a -> new ConsultasResponse.Agrupamento(a.k(), a.silhueta(),
                        a.grupos().stream().map(g -> new ConsultasResponse.Grupo(g.indice(), g.deputados(),
                                new Comum.DeputadoRef(g.medoideId(), g.medoideNome(), null, null),
                                Arrays.stream(g.concordancia()).mapToObj(ConsultasMapper::semNaN).toList())).toList()))
                        .toList(),
                m.silhuetas().stream().map(s -> new ConsultasResponse.Silhueta(s.k(), s.valor())).toList(),
                m.kSugerido(),
                m.partidos().stream().map(p -> new ConsultasResponse.ConcordanciaPartido(p.partido(), p.deputados(),
                        semNaN(p.concordanciaInterna()))).toList());
    }

    /** JSON não tem NaN: concordância sem pares para medir vira null. */
    private static Double semNaN(double v) {
        return Double.isNaN(v) ? null : v;
    }

    public static ConsultasResponse.Visitas visitas(VisitasResultadoDTO r) {
        Visitas v = r.contagens();
        OrigensEAcessos o = r.origens();
        var origens = new ConsultasResponse.OrigensVisitas(o.inicio(), o.fim(), o.minimoPorOrigem(),
                o.origens().stream().map(x -> new ConsultasResponse.OrigemVisita(x.tipo(), x.origem(), x.visitas())).toList(),
                o.acessos().stream().map(x -> new ConsultasResponse.AcessoArquivo(x.tipo(), x.detalhe(), x.requisicoes())).toList());
        return new ConsultasResponse.Visitas(periodo(v.hoje()), periodo(v.semana()), periodo(v.mes()), periodo(v.ano()),
                periodo(v.total()), v.desde(), origens);
    }

    private static ConsultasResponse.PeriodoVisitas periodo(Visitas.Periodo p) {
        return new ConsultasResponse.PeriodoVisitas(p.inicio(), p.visitas(), p.paginas());
    }

    public static ConsultasResponse.SituacaoFonte fonte(ReferenciasConsulta.SituacaoFonte f) {
        return new ConsultasResponse.SituacaoFonte(alvo(f.api()), alvo(f.arquivos()), f.dadosAtualizadosEm(),
                f.recusas().stream().map(ConsultasMapper::pendencia).toList(),
                f.avisos().stream().map(ConsultasMapper::pendencia).toList());
    }

    private static ConsultasResponse.EstadoAlvo alvo(ReferenciasConsulta.EstadoAlvo a) {
        return new ConsultasResponse.EstadoAlvo(a.estado(), a.desde(), a.verificadoEm(), a.latenciaMs(), a.detalhe(),
                a.respondeuEm(), a.publicadoEm());
    }

    private static ConsultasResponse.Pendencia pendencia(ReferenciasConsulta.Pendencia p) {
        return new ConsultasResponse.Pendencia(p.recurso(), p.referencia(), p.quando(), p.motivo(), p.mensagem(),
                p.ultimaBoaEm());
    }

    /** Parâmetros aceitos por método: listas fixas, para o cache do laboratório não crescer sem limite. */
    static final Map<DeteccaoOutliers.Metodo, List<Double>> PARAMETROS_OUTLIERS = Map.of(
            DeteccaoOutliers.Metodo.MAD, List.of(2.5, 3.0, 3.5, 5.0),
            DeteccaoOutliers.Metodo.IQR, List.of(1.5, 3.0),
            DeteccaoOutliers.Metodo.PERCENTIL, List.of(95.0, 99.0, 99.5, 99.9));
    private static final Map<DeteccaoOutliers.Metodo, Double> PARAMETRO_PADRAO = Map.of(
            DeteccaoOutliers.Metodo.MAD, 3.5, DeteccaoOutliers.Metodo.IQR, 1.5, DeteccaoOutliers.Metodo.PERCENTIL, 99.0);

    public static DeteccaoOutliers.Criterio criterio(String metodo, Double parametro, String escala) {
        DeteccaoOutliers.Metodo m = enumOuErro(DeteccaoOutliers.Metodo.class, "metodo", metodo);
        DeteccaoOutliers.Escala e = enumOuErro(DeteccaoOutliers.Escala.class, "escala", escala);
        double p = parametro != null ? parametro : PARAMETRO_PADRAO.get(m);
        if (!PARAMETROS_OUTLIERS.get(m).contains(p)) {
            throw new ParametroInvalidoException("parametro", "para " + m + ", use um de " + PARAMETROS_OUTLIERS.get(m));
        }
        return new DeteccaoOutliers.Criterio(m, p, e);
    }

    private static <E extends Enum<E>> E enumOuErro(Class<E> tipo, String campo, String valor) {
        try {
            return Enum.valueOf(tipo, valor.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ParametroInvalidoException(campo, "use um de " + Arrays.toString(tipo.getEnumConstants()));
        }
    }

    public static ConsultasResponse.LaboratorioOutliers outliers(AnalisesConsulta.LaboratorioOutliers l) {
        return new ConsultasResponse.LaboratorioOutliers(l.ano(),
                new ConsultasResponse.CriterioOutliers(l.criterio().metodo().name(), l.criterio().parametro(),
                        l.criterio().escala().name()),
                l.categoria(), l.lancamentos(), l.avaliados(), l.acima(), reais(l.valorAcima()),
                l.categorias().stream().map(c -> {
                    DeteccaoOutliers.Resumo r = c.resumo();
                    return new ConsultasResponse.CategoriaOutliers(c.id(), c.nome(), r.quantidade(), reais(r.minimo()),
                            reais(r.q1()), reais(r.mediana()), reais(r.q3()), reais(r.maximo()), reais(r.mad()),
                            reais(r.limite()), r.acima(), reais(r.valorAcima()),
                            r.observacao() == null ? null : r.observacao().name());
                }).toList(),
                l.histograma().stream().map(f -> new ConsultasResponse.FaixaHistograma(reais(f.inicio()), reais(f.fim()),
                        f.total(), f.acima())).toList());
    }

    public static ConsultasResponse.LancamentoIncomum lancamentoIncomum(GastosConsulta.LancamentoIncomum l) {
        return new ConsultasResponse.LancamentoIncomum(new Comum.DeputadoRef(l.deputadoId(), l.deputado(), l.partido(), l.uf()),
                l.categoriaId(), l.categoria(), l.fornecedorId(), l.fornecedor(), l.cnpjCpf(), l.data(), l.numDocumento(),
                reais(l.valor()), reais(l.limite()), reais(l.mediana()), razao(l.valor(), l.limite()),
                razao(l.valor(), l.mediana()), l.urlDocumento());
    }

    private static double razao(long valor, long base) {
        return base <= 0 ? 0 : Math.round(valor * 100.0 / base) / 100.0;
    }

    public static ConsultasResponse.Sobreposicao sobreposicao(AnalisesConsulta.Sobreposicao s) {
        return new ConsultasResponse.Sobreposicao(new Comum.FrenteRef(s.a().id(), s.a().titulo()),
                new Comum.FrenteRef(s.b().id(), s.b().titulo()), s.jaccard(), s.emComum(), s.membrosA(), s.membrosB());
    }

    public static ConsultasResponse.Gargalo gargalo(AnalisesConsulta.Gargalo g) {
        return new ConsultasResponse.Gargalo(new Comum.OrgaoRef(g.orgaoId(), g.sigla(), g.nome()), g.passagens(),
                g.medianaDias(), g.p90Dias(), g.paradasAgora());
    }

    // ---------------------------------------------------------------- referências

    public static ConsultasResponse.Referencias referencias(ReferenciasConsulta.Referencias r, int legislaturaAtual) {
        return new ConsultasResponse.Referencias(
                r.legislaturas().stream().map(l -> new ConsultasResponse.Legislatura(l.id(), l.dataInicio(), l.dataFim())).toList(),
                legislaturaAtual,
                r.ufs().stream().map(Conversoes::item).toList(), r.partidos().stream().map(Conversoes::item).toList(),
                r.temas().stream().map(Conversoes::item).toList(),
                r.categoriasDespesa().stream().map(Conversoes::item).toList(),
                r.tiposProposicao().stream().map(Conversoes::item).toList(),
                r.situacoesProposicao().stream().map(Conversoes::item).toList(),
                r.tiposEvento().stream().map(Conversoes::item).toList(),
                r.orgaos().stream().map(Conversoes::item).toList());
    }

    public static ConsultasResponse.Busca busca(String texto, ReferenciasConsulta.BuscaGlobal b) {
        return new ConsultasResponse.Busca(texto, b.deputados().stream().map(Conversoes::item).toList(),
                b.proposicoes().stream().map(Conversoes::item).toList(), b.partidos().stream().map(Conversoes::item).toList(),
                b.orgaos().stream().map(Conversoes::item).toList(), b.frentes().stream().map(Conversoes::item).toList(),
                b.fornecedores().stream().map(Conversoes::item).toList());
    }

    public static ConsultasResponse.SituacaoDados situacao(ReferenciasConsulta.SituacaoDados s) {
        ReferenciasConsulta.Totais t = s.totais();
        return new ConsultasResponse.SituacaoDados(
                s.cargas().stream().map(c -> new ConsultasResponse.UltimaCarga(c.recurso(), c.referencia(),
                        c.concluidaEm(), c.linhas(), c.cargaId(), c.origem(), c.sha256())).toList(),
                new ConsultasResponse.Totais(t.deputados(), t.proposicoes(), t.votacoes(), t.votos(), t.despesas(), t.eventos()),
                new ConsultasResponse.DatasDaBase(s.datas().ultimaVotacao(), s.datas().ultimoEvento(), s.datas().anoDespesas(),
                        s.datas().anoTramitacoes()));
    }

    public static ConsultasResponse.Carga carga(ReferenciasConsulta.Carga c) {
        return new ConsultasResponse.Carga(c.id(), c.fonte(), c.recurso(), c.origem(), c.status(), c.iniciadaEm(),
                c.concluidaEm(), c.linhasLidas(), c.linhasGravadas(), c.erro());
    }

    // ----------------------------------------------------------------

    static void validarIntervalo(LocalDate inicio, LocalDate fim) {
        if (fim.isBefore(inicio)) throw new ParametroInvalidoException("dataFim", "deve ser igual ou posterior a dataInicio");
        if (ChronoUnit.DAYS.between(inicio, fim) > INTERVALO_MAXIMO_DIAS) {
            throw new ParametroInvalidoException("dataInicio", "o intervalo pode ter no máximo 1 ano");
        }
    }

    public static ConsultasResponse.Publico publico(ConsultarPublicoUsecase.Publico p) {
        return new ConsultasResponse.Publico(p.total(), grupos(p.porUf()), grupos(p.porFaixa()), grupos(p.porPerfil()),
                p.uso().stream().map(u -> new ConsultasResponse.UsoPublico(u.acao().name(), u.contas(), grupos(u.porUf()),
                        grupos(u.porFaixa()), grupos(u.porPerfil()))).toList());
    }

    private static List<ConsultasResponse.GrupoPublico> grupos(List<GruposPublicados.Grupo> grupos) {
        return grupos.stream().map(g -> new ConsultasResponse.GrupoPublico(g.chave(), g.contas())).toList();
    }
}
