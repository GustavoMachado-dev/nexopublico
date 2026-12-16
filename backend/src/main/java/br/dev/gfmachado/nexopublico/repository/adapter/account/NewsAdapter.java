package br.dev.gfmachado.nexopublico.repository.adapter.account;

import br.dev.gfmachado.nexopublico.core.model.Follow;
import br.dev.gfmachado.nexopublico.core.model.VotingOutcome;
import br.dev.gfmachado.nexopublico.core.port.account.NewsPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * News per followed item, in parts the site lays out (docs/spec-contas-ia-infra.md, 4.4). Each query reads only the
 * rows after the mark, ordered by identifier: the new mark is the highest identifier returned, so that a reached
 * limit leaves the rest for the next e-mail. Texts go in full: the site clamps them.
 */
@Component
public class NewsAdapter implements NewsPort {

    /** "PL 5826/2026"; documents without a year come from the Chamber with year 0 and get no "/0". */
    private static final String TITLE = "tp.sigla || ' ' || pr.numero || CASE WHEN pr.ano > 0 THEN '/' || pr.ano ELSE '' END";

    private final JdbcClient jdbc;

    public NewsAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Row read: the identifier that becomes the mark, and the news item. */
    private record Row(int id, NewsItem newsItem) {}

    @Override
    public Result find(Follow s, LocalDate since, int limit) {
        return switch (s.kind()) {
            case DEPUTY -> {
                List<Row> votes = deputyVotes(s, since, limit);
                List<Row> authorships = deputyAuthorships(s, since, limit);

                yield new Result(
                    join(votes, authorships),
                    mark(votes, s.votingMark()),
                    mark(authorships, s.proposalMark()),
                    s.proceedingMark()
                );
            }

            case PROPOSAL -> {
                List<Row> proceedings = proceedings(s, since, limit);
                List<Row> votingEvents = proposalVotingEvents(s, since, limit);

                yield new Result(
                    join(proceedings, votingEvents),
                    mark(votingEvents, s.votingMark()),
                    s.proposalMark(),
                    mark(proceedings, s.proceedingMark())
                );
            }

            case THEME -> {
                List<Row> proposals = themeProposals(s, since, limit);

                yield new Result(
                    join(proposals),
                    s.votingMark(),
                    mark(proposals, s.proposalMark()),
                    s.proceedingMark()
                );
            }

            case PLENARY -> {
                List<Row> votingEvents = plenaryVotingEvents(s, since, limit);

                yield new Result(
                    join(votingEvents),
                    mark(votingEvents, s.votingMark()),
                    s.proposalMark(), s.proceedingMark()
                );
            }
        };
    }

    private List<Row> deputyVotes(Follow s, LocalDate since, int limit) {
        return jdbc.sql("""
                        SELECT vt.id, vt.data, vt.id_camara, ov.nome, %s, coalesce(NULLIF(pr.ementa, ''), vt.descricao),
                               vt.aprovacao, vt.descricao, o.sigla
                          FROM core.deputado d
                          JOIN core.voto v        ON v.deputado_id = d.id
                          JOIN core.votacao vt    ON vt.id = v.votacao_id
                          JOIN core.orgao o       ON o.id = vt.orgao_id
                          JOIN core.opcao_voto ov ON ov.id = v.opcao_voto_id
                          LEFT JOIN core.proposicao pr      ON pr.id = vt.proposicao_objeto_id
                          LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE d.id_camara = CAST(:alvo AS integer) AND vt.id > :marca AND vt.data >= :desde
                         ORDER BY vt.id DESC LIMIT :limite
                        """
                        .formatted(TITLE))
                .param("alvo", s.target())
                .param("marca", s.votingMark())
                .param("desde", since)
                .param("limite", limit)
                .query((rs, i) -> new Row(
                    rs.getInt(1),
                    new NewsItem(
                        rs.getObject(2, LocalDate.class),
                        NewsKind.VOTE,
                        rs.getString(5),
                        rs.getString(6),
                        rs.getString(4),
                        outcome(rs, 7, 8),
                        rs.getString(9),
                        "/votacoes/" + rs.getString(3)
                    )
                )
        ).list();
    }

    private List<Row> deputyAuthorships(Follow s, LocalDate since, int limit) {
        return jdbc.sql("""
                        SELECT pr.id, pr.data_apresentacao::date, pr.id_camara, %s, bool_or(a.proponente), pr.ementa
                          FROM core.deputado d
                          JOIN core.autoria a          ON a.deputado_id = d.id
                          JOIN core.proposicao pr      ON pr.id = a.proposicao_id
                          JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE d.id_camara = CAST(:alvo AS integer) AND pr.id > :marca AND pr.data_apresentacao >= :desde
                         GROUP BY pr.id, tp.sigla
                         ORDER BY pr.id DESC LIMIT :limite
                        """.formatted(TITLE))
                .param("alvo", s.target())
                .param("marca", s.proposalMark())
                .param("desde", since)
                .param("limite", limit)
                .query((rs, i) -> new Row(
                    rs.getInt(1),
                    new NewsItem(
                        rs.getObject(2, LocalDate.class),
                        rs.getBoolean(5) ? NewsKind.AUTHORSHIP : NewsKind.CO_AUTHORSHIP,
                        rs.getString(4),
                        rs.getString(6),
                        null,
                        null,
                        null,
                        "/proposicoes/" + rs.getInt(3)
                    )
                )
        ).list();
    }

    private List<Row> proceedings(Follow s, LocalDate since, int limit) {
        return jdbc.sql("""
                        SELECT tr.sequencia, tr.data_hora::date, coalesce(tt.nome, 'Tramitação'), o.sigla, NULLIF(btrim(tr.despacho), '')
                          FROM core.proposicao pr
                          JOIN core.tramitacao tr ON tr.proposicao_id = pr.id
                          LEFT JOIN core.tipo_tramitacao tt ON tt.id = tr.tipo_tramitacao_id
                          LEFT JOIN core.orgao o ON o.id = tr.orgao_id
                         WHERE pr.id_camara = CAST(:alvo AS integer) AND tr.sequencia > :marca AND tr.data_hora >= :desde
                         ORDER BY tr.sequencia DESC LIMIT :limite
                        """)
                .param("alvo", s.target())
                .param("marca", s.proceedingMark())
                .param("desde", since)
                .param("limite", limit)
                .query((rs, i) -> new Row(
                    rs.getInt(1),
                    new NewsItem(
                        rs.getObject(2, LocalDate.class),
                        NewsKind.PROCEEDING,
                        rs.getString(3),
                        rs.getString(5),
                        null,
                        null,
                        rs.getString(4),
                        "/proposicoes/" + s.target()
                    )
                )
        ).list();
    }

    private List<Row> proposalVotingEvents(Follow s, LocalDate since, int limit) {
        return jdbc.sql("""
                        SELECT vt.id, vt.data, vt.id_camara, vt.descricao, vt.aprovacao, o.sigla
                          FROM core.proposicao pr
                          JOIN core.votacao vt ON vt.proposicao_objeto_id = pr.id
                                              OR EXISTS (SELECT 1 FROM core.votacao_proposicao vp
                                                          WHERE vp.votacao_id = vt.id AND vp.proposicao_id = pr.id)
                          JOIN core.orgao o    ON o.id = vt.orgao_id
                         WHERE pr.id_camara = CAST(:alvo AS integer) AND vt.id > :marca AND vt.data >= :desde
                         ORDER BY vt.id DESC LIMIT :limite
                        """)
                .param("alvo", s.target())
                .param("marca", s.votingMark())
                .param("desde", since)
                .param("limite", limit)
                .query((rs, i) -> votingEvent(rs, null, 4, 5, 6))
        .list();
    }

    private List<Row> themeProposals(Follow s, LocalDate since, int limit) {
        return jdbc.sql("""
                        SELECT pr.id, pr.data_apresentacao::date, pr.id_camara, %s, pr.ementa
                          FROM core.tema t
                          JOIN core.proposicao_tema pt ON pt.tema_id = t.id
                          JOIN core.proposicao pr      ON pr.id = pt.proposicao_id
                          JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE t.cod_camara = CAST(:alvo AS integer) AND pr.id > :marca AND pr.data_apresentacao >= :desde
                         ORDER BY pr.id DESC LIMIT :limite
                        """.formatted(TITLE))
                    .param("alvo", s.target())
                    .param("marca", s.proposalMark())
                    .param("desde", since)
                    .param("limite", limit)
                    .query((rs, i) -> new Row(
                        rs.getInt(1),
                        new NewsItem(
                            rs.getObject(2, LocalDate.class),
                            NewsKind.PROPOSAL,
                            rs.getString(4),
                            rs.getString(5),
                            null,
                            null,
                            null,
                            "/proposicoes/" + rs.getInt(3)
                        )
                    )
        ).list();
    }

    private List<Row> plenaryVotingEvents(Follow s, LocalDate since, int limit) {
        return jdbc.sql("""
                        SELECT vt.id, vt.data, vt.id_camara, %s, vt.descricao, vt.aprovacao, o.sigla
                          FROM core.votacao vt
                          JOIN core.orgao o ON o.id = vt.orgao_id
                          LEFT JOIN core.proposicao pr      ON pr.id = vt.proposicao_objeto_id
                          LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE o.id_camara = 180 AND vt.nominal AND vt.id > :marca AND vt.data >= :desde
                         ORDER BY vt.id DESC LIMIT :limite
                        """.formatted(TITLE))
                .param("marca", s.votingMark())
                .param("desde", since)
                .param("limite", limit)
                .query((rs, i) -> votingEvent(rs, rs.getString(4), 5, 6, 7))
        .list();
    }

    /**
     * Voting event row (id, date, Chamber id first). The Chamber's description already carries the outcome and the
     * tally ("Aprovado o requerimento. Sim: 300; Não: 100"); without it, "votação registrada".
     */
    private static Row votingEvent(ResultSet rs, String title, int description, int approved, int body) throws SQLException {
        String d = rs.getString(description);

        return new Row(
            rs.getInt(1),
            new NewsItem(
                rs.getObject(2, LocalDate.class),
                NewsKind.VOTING,
                title,
                d == null || d.isBlank() ? "votação registrada" : d,
                null,
                outcome(rs, approved, description),
                rs.getString(body),
                "/votacoes/" + rs.getString(3)
            )
        );
    }

    /** Outcome from the approval flag or, when it is empty, from the description (as on the voting pages). */
    private static VotingOutcome outcome(ResultSet rs, int approved, int description) throws SQLException {
        return VotingOutcome.from(
            rs.getObject(approved, Boolean.class),
            rs.getString(description)
        );
    }

    private static int mark(List<Row> rows, int current) {
        return rows.stream().mapToInt(Row::id).max().orElse(current);
    }

    @SafeVarargs
    private static List<NewsItem> join(List<Row>... lists) {
        List<NewsItem> everyOne = new ArrayList<>();
        for (List<Row> l : lists) l.forEach(x -> everyOne.add(x.newsItem()));
        everyOne.sort(Comparator.comparing(NewsItem::date).reversed());
        return everyOne;
    }
}
