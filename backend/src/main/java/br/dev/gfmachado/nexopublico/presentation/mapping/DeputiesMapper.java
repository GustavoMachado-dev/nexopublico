package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.consulta.DeputyComparisonDTO;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalysisQueries;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputyQueries;
import br.dev.gfmachado.nexopublico.presentation.request.QueriesRequest;
import br.dev.gfmachado.nexopublico.presentation.response.Common;
import br.dev.gfmachado.nexopublico.presentation.response.DeputiesResponse;
import br.dev.gfmachado.nexopublico.presentation.response.DeputySpendingResponse;

import java.time.LocalDate;
import java.util.Locale;

import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.indicador;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.reais;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversions.urlFoto;

/** Requests ↔ filtros e modelos de consulta ↔ respostas de /api/deputados. */
public final class DeputiesMapper {

    private DeputiesMapper() {}

    public static DeputyQueries.Filter filtro(QueriesRequest.Deputies r, int legislaturaPadrao) {
        DeputyQueries.SortOrder ordem = switch (r.ordenarPor() == null ? "nome" : r.ordenarPor()) {
            case "gasto" -> DeputyQueries.SortOrder.GASTO;
            case "presenca" -> DeputyQueries.SortOrder.PRESENCA;
            case "fidelidade" -> DeputyQueries.SortOrder.FIDELIDADE;
            case "alinhamentoGoverno" -> DeputyQueries.SortOrder.ALINHAMENTO_GOVERNO;
            case "proposicoes" -> DeputyQueries.SortOrder.PROPOSICOES;
            default -> DeputyQueries.SortOrder.NOME;
        };
        boolean decrescente = r.ordem() == null ? ordem != DeputyQueries.SortOrder.NOME : r.ordem().equals("desc");
        return new DeputyQueries.Filter(r.legislatura() != null ? r.legislatura() : legislaturaPadrao, r.nome(),
                r.partido(), r.uf(), r.sexo(), r.emExercicio(), ordem, decrescente, Pagination.pagina(r.pagina()),
                Pagination.itens(r.itens()));
    }

    public static DeputiesResponse.Metrics metricas(DeputyQueries.Metrics m) {
        return new DeputiesResponse.Metrics(reais(m.gasto()), m.lancamentos(),
                indicador(m.votosRegistrados(), m.votacoesEmExercicio()),
                indicador(m.fieisAoPartido(), m.comOrientacaoPartido()),
                indicador(m.alinhadosAoGoverno(), m.comOrientacaoGoverno()),
                indicador(m.presencasEmReunioes(), m.reunioesComoMembro()),
                m.proposicoesApresentadas(), m.proposicoesTransformadas());
    }

    public static DeputiesResponse.Listing listagem(DeputyQueries.Listing l) {
        return new DeputiesResponse.Listing(l.id(), l.nome(), l.partido(), l.uf(), l.situacao(), urlFoto(l.id()),
                metricas(l.metricas()), l.gastoMensal() == null ? null : new DeputiesResponse.MonthlySpending(
                        l.gastoMensal().ano(), l.gastoMensal().centavos().stream().map(Conversions::reais).toList()));
    }

    public static DeputiesResponse.Distribution distribuicao(DeputyQueries.Distribution d) {
        return new DeputiesResponse.Distribution(d.legislatura(), d.gasto().stream().map(Conversions::reais).toList(),
                d.presencaVotacoes(), d.fidelidade(), d.alinhamentoGoverno(), d.presencaReunioes(),
                d.proposicoesApresentadas());
    }

    static DeputiesResponse.Medians medianas(DeputyQueries.Medians m) {
        return m == null ? null : new DeputiesResponse.Medians(reais(m.gasto()), m.presencaVotacoes(),
                m.fidelidade(), m.alinhamentoGoverno(), m.presencaReunioes(), m.proposicoesApresentadas());
    }

    public static DeputiesResponse.Mandate mandato(DeputyQueries.Mandate m) {
        return m == null ? null : new DeputiesResponse.Mandate(m.legislatura(), m.partido(), m.uf(), m.situacao(),
                m.condicao(), m.inicio(), m.fim());
    }

    public static DeputiesResponse.Profile perfil(DeputyQueries.ComparedProfile c) {
        DeputyQueries.Profile p = c.perfil();
        return new DeputiesResponse.Profile(p.id(), p.nome(), p.nomeCivil(), p.sexo(), p.nascimento(),
                p.falecimento(), new DeputiesResponse.Birthplace(p.ufNascimento(), p.municipioNascimento()),
                p.email(), p.website(), p.redesSociais(), urlFoto(p.id()), p.legislaturaInicial(),
                p.legislaturaFinal(), mandato(p.mandatoAtual()), p.legislatura(), metricas(p.metricas()),
                new DeputiesResponse.Comparison(medianas(c.medianasCamara()), medianas(c.medianasPartido())),
                p.frentes(), p.comissoesAtuais(), p.relatorias());
    }

    public static DeputiesResponse.Vote voto(DeputyQueries.Vote v) {
        boolean divergiu = ("Sim".equals(v.orientacaoPartido()) || "Não".equals(v.orientacaoPartido()))
                && !v.orientacaoPartido().equals(v.voto());
        return new DeputiesResponse.Vote(v.votacaoId(), v.data(), v.orgao(), v.descricao(),
                Conversions.proposicao(v.proposicao()), v.voto(), v.orientacaoPartido(), v.orientacaoGoverno(),
                divergiu, v.aprovada(), Conversions.resultado(v.aprovada(), v.descricao()));
    }

    public static DeputiesResponse.Authorship autoria(DeputyQueries.Authorship a) {
        return new DeputiesResponse.Authorship(a.proposicaoId(), a.titulo(), a.ementa(), a.apresentacao(), a.situacao(),
                a.proponente(), a.ordemAssinatura());
    }

    public static DeputiesResponse.Activity atuacao(DeputyQueries.Activity a, int legislatura) {
        LocalDate hoje = LocalDate.now();
        return new DeputiesResponse.Activity(legislatura,
                a.orgaos().stream().map(o -> new DeputiesResponse.BodyRole(
                        new Common.LegislativeBodyRef(o.orgaoId(), o.sigla(), o.nome()), o.cargo(), o.inicio(), o.fim(),
                        o.fim() == null || !o.fim().isBefore(hoje))).toList(),
                a.frentes().stream().map(f -> new DeputiesResponse.FrontMember(
                        new Common.ParliamentaryFrontRef(f.frenteId(), f.titulo()), f.cargo())).toList(),
                a.relatorias());
    }

    public static DeputiesResponse.SimilarDeputy semelhante(AnalysisQueries.Similarity s) {
        return new DeputiesResponse.SimilarDeputy(new Common.DeputyRef(s.id(), s.nome(), s.partido(), s.uf()),
                Math.round(s.concordancia() * 1000) / 10.0, s.votacoesEmComum());
    }

    public static DeputiesResponse.DeputyComparison comparacao(DeputyComparisonDTO c) {
        return new DeputiesResponse.DeputyComparison(c.legislatura(),
                c.perfis().stream().map(DeputiesMapper::perfil).toList(),
                c.pares().stream().map(p -> new DeputiesResponse.ComparedPair(p.deputadoA(), p.deputadoB(),
                        p.concordancia() == null ? null : Math.round(p.concordancia() * 1000) / 10.0,
                        p.votacoesEmComum())).toList(),
                c.ano(),
                c.gastos().stream().map(g -> new DeputiesResponse.ComparedSpending(g.idCamara(),
                        g.porCategoria().stream().map(cat -> new DeputySpendingResponse.Category(
                                cat.tipoDespesaId(), cat.categoria(), reais(cat.totalLiquido()), cat.lancamentos())).toList()))
                        .toList());
    }

    static String minusculo(String s) {
        return s == null ? null : s.toLowerCase(Locale.ROOT);
    }
}
