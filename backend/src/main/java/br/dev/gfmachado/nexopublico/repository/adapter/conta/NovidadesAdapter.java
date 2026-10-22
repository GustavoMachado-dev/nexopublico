package br.dev.gfmachado.nexopublico.repository.adapter.conta;

import br.dev.gfmachado.nexopublico.core.model.Seguimento;
import br.dev.gfmachado.nexopublico.core.port.conta.NovidadesPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Novidades por item seguido, em texto factual (docs/spec-contas-ia-infra.md, 4.4). Cada consulta lê só as linhas
 * depois da marca, ordenadas pelo identificador: a marca nova é o maior identificador devolvido, de modo que um
 * limite atingido deixa o resto para o próximo e-mail.
 */
@Component
public class NovidadesAdapter implements NovidadesPorta {

    private static final String TITULO = "tp.sigla || ' ' || pr.numero || '/' || pr.ano";
    private static final String RESULTADO = "CASE vt.aprovacao WHEN true THEN 'aprovada' WHEN false THEN 'rejeitada' END";

    private final JdbcClient jdbc;

    public NovidadesAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Linha lida: o identificador que vira marca e a novidade. */
    private record Linha(int id, Novidade novidade) {}

    @Override
    public Resultado buscar(Seguimento s, LocalDate desde, int limite) {
        return switch (s.tipo()) {
            case DEPUTADO -> {
                List<Linha> votos = votosDoDeputado(s, desde, limite);
                List<Linha> autorias = autoriasDoDeputado(s, desde, limite);
                yield new Resultado(juntar(votos, autorias), marca(votos, s.marcaVotacao()), marca(autorias, s.marcaProposicao()), s.marcaTramitacao());
            }
            case PROPOSICAO -> {
                List<Linha> tramitacoes = tramitacoes(s, desde, limite);
                List<Linha> votacoes = votacoesDaProposicao(s, desde, limite);
                yield new Resultado(juntar(tramitacoes, votacoes), marca(votacoes, s.marcaVotacao()), s.marcaProposicao(),
                        marca(tramitacoes, s.marcaTramitacao()));
            }
            case TEMA -> {
                List<Linha> proposicoes = proposicoesDoTema(s, desde, limite);
                yield new Resultado(juntar(proposicoes), s.marcaVotacao(), marca(proposicoes, s.marcaProposicao()), s.marcaTramitacao());
            }
            case PLENARIO -> {
                List<Linha> votacoes = votacoesDoPlenario(s, desde, limite);
                yield new Resultado(juntar(votacoes), marca(votacoes, s.marcaVotacao()), s.marcaProposicao(), s.marcaTramitacao());
            }
        };
    }

    private List<Linha> votosDoDeputado(Seguimento s, LocalDate desde, int limite) {
        return jdbc.sql("""
                        SELECT vt.id, vt.data, vt.id_camara, ov.nome, coalesce(%s, left(vt.descricao, 120)), %s, o.sigla
                          FROM core.deputado d
                          JOIN core.voto v        ON v.deputado_id = d.id
                          JOIN core.votacao vt    ON vt.id = v.votacao_id
                          JOIN core.orgao o       ON o.id = vt.orgao_id
                          JOIN core.opcao_voto ov ON ov.id = v.opcao_voto_id
                          LEFT JOIN core.proposicao pr      ON pr.id = vt.proposicao_objeto_id
                          LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE d.id_camara = CAST(:alvo AS integer) AND vt.id > :marca AND vt.data >= :desde
                         ORDER BY vt.id LIMIT :limite
                        """.formatted(TITULO, RESULTADO))
                .param("alvo", s.alvo()).param("marca", s.marcaVotacao()).param("desde", desde).param("limite", limite)
                .query((rs, i) -> new Linha(rs.getInt(1), new Novidade(rs.getObject(2, LocalDate.class),
                        "Votou " + rs.getString(4) + ": " + rs.getString(5) + resultado(rs.getString(6)) + " (" + rs.getString(7) + ")",
                        "/votacoes/" + rs.getString(3))))
                .list();
    }

    private List<Linha> autoriasDoDeputado(Seguimento s, LocalDate desde, int limite) {
        return jdbc.sql("""
                        SELECT pr.id, pr.data_apresentacao::date, pr.id_camara, %s, bool_or(a.proponente), left(pr.ementa, 200)
                          FROM core.deputado d
                          JOIN core.autoria a          ON a.deputado_id = d.id
                          JOIN core.proposicao pr      ON pr.id = a.proposicao_id
                          JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE d.id_camara = CAST(:alvo AS integer) AND pr.id > :marca AND pr.data_apresentacao >= :desde
                         GROUP BY pr.id, tp.sigla
                         ORDER BY pr.id LIMIT :limite
                        """.formatted(TITULO))
                .param("alvo", s.alvo()).param("marca", s.marcaProposicao()).param("desde", desde).param("limite", limite)
                .query((rs, i) -> new Linha(rs.getInt(1), new Novidade(rs.getObject(2, LocalDate.class),
                        (rs.getBoolean(5) ? "Apresentou " : "Coassinou ") + rs.getString(4) + ": " + rs.getString(6),
                        "/proposicoes/" + rs.getInt(3))))
                .list();
    }

    private List<Linha> tramitacoes(Seguimento s, LocalDate desde, int limite) {
        return jdbc.sql("""
                        SELECT tr.sequencia, tr.data_hora::date, coalesce(tt.nome, 'Tramitação'), o.sigla, left(tr.despacho, 200)
                          FROM core.proposicao pr
                          JOIN core.tramitacao tr ON tr.proposicao_id = pr.id
                          LEFT JOIN core.tipo_tramitacao tt ON tt.id = tr.tipo_tramitacao_id
                          LEFT JOIN core.orgao o ON o.id = tr.orgao_id
                         WHERE pr.id_camara = CAST(:alvo AS integer) AND tr.sequencia > :marca AND tr.data_hora >= :desde
                         ORDER BY tr.sequencia LIMIT :limite
                        """)
                .param("alvo", s.alvo()).param("marca", s.marcaTramitacao()).param("desde", desde).param("limite", limite)
                .query((rs, i) -> new Linha(rs.getInt(1), new Novidade(rs.getObject(2, LocalDate.class),
                        rs.getString(3) + (rs.getString(4) == null ? "" : " (" + rs.getString(4) + ")")
                                + (rs.getString(5) == null ? "" : ": " + rs.getString(5)),
                        "/proposicoes/" + s.alvo())))
                .list();
    }

    private List<Linha> votacoesDaProposicao(Seguimento s, LocalDate desde, int limite) {
        return jdbc.sql("""
                        SELECT vt.id, vt.data, vt.id_camara, left(vt.descricao, 200), %s, o.sigla
                          FROM core.proposicao pr
                          JOIN core.votacao vt ON vt.proposicao_objeto_id = pr.id
                                              OR EXISTS (SELECT 1 FROM core.votacao_proposicao vp
                                                          WHERE vp.votacao_id = vt.id AND vp.proposicao_id = pr.id)
                          JOIN core.orgao o    ON o.id = vt.orgao_id
                         WHERE pr.id_camara = CAST(:alvo AS integer) AND vt.id > :marca AND vt.data >= :desde
                         ORDER BY vt.id LIMIT :limite
                        """.formatted(RESULTADO))
                .param("alvo", s.alvo()).param("marca", s.marcaVotacao()).param("desde", desde).param("limite", limite)
                .query((rs, i) -> new Linha(rs.getInt(1), new Novidade(rs.getObject(2, LocalDate.class),
                        "Votação (" + rs.getString(6) + "): " + descricao(rs.getString(4), rs.getString(5)),
                        "/votacoes/" + rs.getString(3))))
                .list();
    }

    private List<Linha> proposicoesDoTema(Seguimento s, LocalDate desde, int limite) {
        return jdbc.sql("""
                        SELECT pr.id, pr.data_apresentacao::date, pr.id_camara, %s, left(pr.ementa, 200)
                          FROM core.tema t
                          JOIN core.proposicao_tema pt ON pt.tema_id = t.id
                          JOIN core.proposicao pr      ON pr.id = pt.proposicao_id
                          JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE t.cod_camara = CAST(:alvo AS integer) AND pr.id > :marca AND pr.data_apresentacao >= :desde
                         ORDER BY pr.id LIMIT :limite
                        """.formatted(TITULO))
                .param("alvo", s.alvo()).param("marca", s.marcaProposicao()).param("desde", desde).param("limite", limite)
                .query((rs, i) -> new Linha(rs.getInt(1), new Novidade(rs.getObject(2, LocalDate.class),
                        rs.getString(4) + ": " + rs.getString(5), "/proposicoes/" + rs.getInt(3))))
                .list();
    }

    private List<Linha> votacoesDoPlenario(Seguimento s, LocalDate desde, int limite) {
        return jdbc.sql("""
                        SELECT vt.id, vt.data, vt.id_camara, coalesce(%s || ': ', ''), left(vt.descricao, 200), %s
                          FROM core.votacao vt
                          JOIN core.orgao o ON o.id = vt.orgao_id
                          LEFT JOIN core.proposicao pr      ON pr.id = vt.proposicao_objeto_id
                          LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE o.id_camara = 180 AND vt.nominal AND vt.id > :marca AND vt.data >= :desde
                         ORDER BY vt.id LIMIT :limite
                        """.formatted(TITULO, RESULTADO))
                .param("marca", s.marcaVotacao()).param("desde", desde).param("limite", limite)
                .query((rs, i) -> new Linha(rs.getInt(1), new Novidade(rs.getObject(2, LocalDate.class),
                        rs.getString(4) + descricao(rs.getString(5), rs.getString(6)),
                        "/votacoes/" + rs.getString(3))))
                .list();
    }

    private static String resultado(String r) {
        return r == null ? "" : ", " + r;
    }

    /** A descrição da Câmara já traz o resultado e o placar ("Aprovado o requerimento. Sim: 300; Não: 100"); sem ela, o resultado. */
    private static String descricao(String descricao, String resultado) {
        if (descricao != null && !descricao.isBlank()) return descricao;
        return resultado == null ? "votação registrada" : resultado;
    }

    private static int marca(List<Linha> linhas, int atual) {
        return linhas.stream().mapToInt(Linha::id).max().orElse(atual);
    }

    @SafeVarargs
    private static List<Novidade> juntar(List<Linha>... listas) {
        List<Novidade> todas = new ArrayList<>();
        for (List<Linha> l : listas) l.forEach(x -> todas.add(x.novidade()));
        todas.sort(Comparator.comparing(Novidade::data));
        return todas;
    }
}
