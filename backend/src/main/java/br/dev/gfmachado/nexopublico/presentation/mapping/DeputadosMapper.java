package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.consulta.ComparacaoDeputadosDTO;
import br.dev.gfmachado.nexopublico.core.model.consulta.AnalisesConsulta;
import br.dev.gfmachado.nexopublico.core.model.consulta.DeputadosConsulta;
import br.dev.gfmachado.nexopublico.presentation.request.ConsultasRequest;
import br.dev.gfmachado.nexopublico.presentation.response.Comum;
import br.dev.gfmachado.nexopublico.presentation.response.DeputadosResponse;
import br.dev.gfmachado.nexopublico.presentation.response.GastosDeputadoResponse;

import java.time.LocalDate;
import java.util.Locale;

import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes.indicador;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes.reais;
import static br.dev.gfmachado.nexopublico.presentation.mapping.Conversoes.urlFoto;

/** Requests ↔ filtros e modelos de consulta ↔ respostas de /api/deputados. */
public final class DeputadosMapper {

    private DeputadosMapper() {}

    public static DeputadosConsulta.Filtro filtro(ConsultasRequest.Deputados r, int legislaturaPadrao) {
        DeputadosConsulta.Ordem ordem = switch (r.ordenarPor() == null ? "nome" : r.ordenarPor()) {
            case "gasto" -> DeputadosConsulta.Ordem.GASTO;
            case "presenca" -> DeputadosConsulta.Ordem.PRESENCA;
            case "fidelidade" -> DeputadosConsulta.Ordem.FIDELIDADE;
            case "alinhamentoGoverno" -> DeputadosConsulta.Ordem.ALINHAMENTO_GOVERNO;
            case "proposicoes" -> DeputadosConsulta.Ordem.PROPOSICOES;
            default -> DeputadosConsulta.Ordem.NOME;
        };
        boolean decrescente = r.ordem() == null ? ordem != DeputadosConsulta.Ordem.NOME : r.ordem().equals("desc");
        return new DeputadosConsulta.Filtro(r.legislatura() != null ? r.legislatura() : legislaturaPadrao, r.nome(),
                r.partido(), r.uf(), r.sexo(), r.emExercicio(), ordem, decrescente, Paginacao.pagina(r.pagina()),
                Paginacao.itens(r.itens()));
    }

    public static DeputadosResponse.Metricas metricas(DeputadosConsulta.Metricas m) {
        return new DeputadosResponse.Metricas(reais(m.gasto()), m.lancamentos(),
                indicador(m.votosRegistrados(), m.votacoesEmExercicio()),
                indicador(m.fieisAoPartido(), m.comOrientacaoPartido()),
                indicador(m.alinhadosAoGoverno(), m.comOrientacaoGoverno()),
                indicador(m.presencasEmReunioes(), m.reunioesComoMembro()),
                m.proposicoesApresentadas(), m.proposicoesTransformadas());
    }

    public static DeputadosResponse.Listagem listagem(DeputadosConsulta.Listagem l) {
        return new DeputadosResponse.Listagem(l.id(), l.nome(), l.partido(), l.uf(), l.situacao(), urlFoto(l.id()),
                metricas(l.metricas()), l.gastoMensal() == null ? null : new DeputadosResponse.GastoMensal(
                        l.gastoMensal().ano(), l.gastoMensal().centavos().stream().map(Conversoes::reais).toList()));
    }

    public static DeputadosResponse.Distribuicao distribuicao(DeputadosConsulta.Distribuicao d) {
        return new DeputadosResponse.Distribuicao(d.legislatura(), d.gasto().stream().map(Conversoes::reais).toList(),
                d.presencaVotacoes(), d.fidelidade(), d.alinhamentoGoverno(), d.presencaReunioes(),
                d.proposicoesApresentadas());
    }

    static DeputadosResponse.Medianas medianas(DeputadosConsulta.Medianas m) {
        return m == null ? null : new DeputadosResponse.Medianas(reais(m.gasto()), m.presencaVotacoes(),
                m.fidelidade(), m.alinhamentoGoverno(), m.presencaReunioes(), m.proposicoesApresentadas());
    }

    public static DeputadosResponse.Mandato mandato(DeputadosConsulta.Mandato m) {
        return m == null ? null : new DeputadosResponse.Mandato(m.legislatura(), m.partido(), m.uf(), m.situacao(),
                m.condicao(), m.inicio(), m.fim());
    }

    public static DeputadosResponse.Perfil perfil(DeputadosConsulta.PerfilComparado c) {
        DeputadosConsulta.Perfil p = c.perfil();
        return new DeputadosResponse.Perfil(p.id(), p.nome(), p.nomeCivil(), p.sexo(), p.nascimento(),
                p.falecimento(), new DeputadosResponse.Naturalidade(p.ufNascimento(), p.municipioNascimento()),
                p.email(), p.website(), p.redesSociais(), urlFoto(p.id()), p.legislaturaInicial(),
                p.legislaturaFinal(), mandato(p.mandatoAtual()), p.legislatura(), metricas(p.metricas()),
                new DeputadosResponse.Comparacao(medianas(c.medianasCamara()), medianas(c.medianasPartido())),
                p.frentes(), p.comissoesAtuais(), p.relatorias());
    }

    public static DeputadosResponse.Voto voto(DeputadosConsulta.Voto v) {
        boolean divergiu = ("Sim".equals(v.orientacaoPartido()) || "Não".equals(v.orientacaoPartido()))
                && !v.orientacaoPartido().equals(v.voto());
        return new DeputadosResponse.Voto(v.votacaoId(), v.data(), v.orgao(), v.descricao(),
                Conversoes.proposicao(v.proposicao()), v.voto(), v.orientacaoPartido(), v.orientacaoGoverno(),
                divergiu, v.aprovada(), Conversoes.resultado(v.aprovada(), v.descricao()));
    }

    public static DeputadosResponse.Autoria autoria(DeputadosConsulta.Autoria a) {
        return new DeputadosResponse.Autoria(a.proposicaoId(), a.titulo(), a.ementa(), a.apresentacao(), a.situacao(),
                a.proponente(), a.ordemAssinatura());
    }

    public static DeputadosResponse.Atuacao atuacao(DeputadosConsulta.Atuacao a, int legislatura) {
        LocalDate hoje = LocalDate.now();
        return new DeputadosResponse.Atuacao(legislatura,
                a.orgaos().stream().map(o -> new DeputadosResponse.CargoOrgao(
                        new Comum.OrgaoRef(o.orgaoId(), o.sigla(), o.nome()), o.cargo(), o.inicio(), o.fim(),
                        o.fim() == null || !o.fim().isBefore(hoje))).toList(),
                a.frentes().stream().map(f -> new DeputadosResponse.FrenteMembro(
                        new Comum.FrenteRef(f.frenteId(), f.titulo()), f.cargo())).toList(),
                a.relatorias());
    }

    public static DeputadosResponse.Semelhante semelhante(AnalisesConsulta.Semelhanca s) {
        return new DeputadosResponse.Semelhante(new Comum.DeputadoRef(s.id(), s.nome(), s.partido(), s.uf()),
                Math.round(s.concordancia() * 1000) / 10.0, s.votacoesEmComum());
    }

    public static DeputadosResponse.ComparacaoDeputados comparacao(ComparacaoDeputadosDTO c) {
        return new DeputadosResponse.ComparacaoDeputados(c.legislatura(),
                c.perfis().stream().map(DeputadosMapper::perfil).toList(),
                c.pares().stream().map(p -> new DeputadosResponse.ParComparado(p.deputadoA(), p.deputadoB(),
                        p.concordancia() == null ? null : Math.round(p.concordancia() * 1000) / 10.0,
                        p.votacoesEmComum())).toList(),
                c.ano(),
                c.gastos().stream().map(g -> new DeputadosResponse.GastosComparados(g.idCamara(),
                        g.porCategoria().stream().map(cat -> new GastosDeputadoResponse.Categoria(
                                cat.tipoDespesaId(), cat.categoria(), reais(cat.totalLiquido()), cat.lancamentos())).toList()))
                        .toList());
    }

    static String minusculo(String s) {
        return s == null ? null : s.toLowerCase(Locale.ROOT);
    }
}
