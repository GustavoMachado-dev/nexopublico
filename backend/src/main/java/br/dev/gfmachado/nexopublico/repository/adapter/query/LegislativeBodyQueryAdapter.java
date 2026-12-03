package br.dev.gfmachado.nexopublico.repository.adapter.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.LegislativeBodyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.LegislativeBodyQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Array;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.query.DeputyQueryAdapter.emptyToNull;

/** Implements {@link br.dev.gfmachado.nexopublico.core.port.query.LegislativeBodyQueryPort} with projections. */
@Component
public class LegislativeBodyQueryAdapter implements LegislativeBodyQueryPort {

    private final JdbcClient jdbc;

    public LegislativeBodyQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<LegislativeBodyQueries.Listing> list(LegislativeBodyQueries.Filter f) {
        Map<String, Object> p = new HashMap<>();

        p.put("busca", emptyToNull(f.search()));
        p.put("tipo", f.kind());
        p.put("ativos", f.activeOnly());

        String fromWhere = """
                  FROM core.orgao o
                  LEFT JOIN core.tipo_orgao t ON t.id = o.tipo_orgao_id
                  LEFT JOIN LATERAL (
                      SELECT count(DISTINCT m.deputado_id) AS n FROM core.membro_orgao m
                       WHERE m.orgao_id = o.id AND COALESCE(m.fim, 'infinity'::date) >= current_date) mem ON true
                 WHERE (CAST(:busca AS text) IS NULL OR upper(o.sigla) = upper(:busca)
                        OR core.normalizar(o.nome) LIKE '%' || core.normalizar(:busca) || '%')
                   AND (CAST(:tipo AS integer) IS NULL OR t.cod_camara = :tipo)
                   AND (NOT :ativos OR (o.data_fim IS NULL
                        AND COALESCE(o.situacao, '') NOT IN ('Extinta', 'Desconstituida', 'Encerrada') AND mem.n > 0))
                """;

        long total = jdbc.sql("SELECT count(*) " + fromWhere)
                        .params(p)
                        .query(Long.class)
        .single();

        p.put("limite", f.size());
        p.put("deslocamento", f.offset());

        List<LegislativeBodyQueries.Listing> items = jdbc.sql("SELECT o.id_camara, o.sigla, o.nome, t.nome, o.situacao, mem.n "
                        + fromWhere + " ORDER BY mem.n DESC, o.sigla LIMIT :limite OFFSET :deslocamento")
                        .params(p)
                        .query(
                                (rs, i) -> new LegislativeBodyQueries.Listing(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getString(5),
                                        rs.getInt(6)
                                )
                        )
        .list();

        return new Page<>(items, f.page(), f.size(), total);
    }

    @Override
    public Optional<LegislativeBodyQueries.Detail> detail(int id, int year) {
        record Cab(
                int internal,
                String acronym,
                String name,
                String nickname,
                String kind,
                String situation,
                String house,
                String room
        ) {}

        Optional<Cab> hdr = jdbc.sql("""
                        SELECT o.id, o.sigla, o.nome, o.apelido, t.nome, o.situacao, o.casa, o.sala
                          FROM core.orgao o LEFT JOIN core.tipo_orgao t ON t.id = o.tipo_orgao_id
                         WHERE o.id_camara = :id
                        """)
                        .param("id", id)
                        .query(
                                (rs, i) -> new Cab(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getString(5),
                                        rs.getString(6),
                                        rs.getString(7),
                                        rs.getString(8)
                                )
                        )
        .optional();

        if (hdr.isEmpty()) return Optional.empty();

        Cab c = hdr.get();

        List<LegislativeBodyQueries.Member> members = jdbc.sql("""
                        SELECT d.id_camara, d.nome_parlamentar, p.sigla, mm.uf, m.titulo, m.inicio
                          FROM core.membro_orgao m
                          JOIN core.deputado d ON d.id = m.deputado_id
                          LEFT JOIN LATERAL (
                              SELECT x.partido_id, x.uf FROM core.deputado_mandato x
                               WHERE x.deputado_id = m.deputado_id ORDER BY x.inicio DESC, x.id DESC LIMIT 1) mm ON true
                          LEFT JOIN core.partido p ON p.id = mm.partido_id
                         WHERE m.orgao_id = :o AND COALESCE(m.fim, 'infinity'::date) >= current_date
                         ORDER BY CASE WHEN m.titulo ILIKE 'Presidente' THEN 0 WHEN m.titulo ILIKE '%Vice-Presidente' THEN 1
                                       WHEN m.titulo = 'Titular' THEN 2 ELSE 3 END, d.nome_parlamentar
                        """)
                        .param("o", c.internal())
                        .query(
                                (rs, i) -> new LegislativeBodyQueries.Member(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getString(5),
                                        rs.getObject(6, LocalDate.class)
                                )
                        )
        .list();

        int[] meetings = jdbc.sql("""
                        SELECT count(*) FILTER (WHERE se.nome LIKE 'Encerrada%'), count(*) FILTER (WHERE se.nome = 'Cancelada')
                          FROM core.evento e
                          JOIN core.evento_orgao eo    ON eo.evento_id = e.id AND eo.orgao_id = :o
                          JOIN core.situacao_evento se ON se.id = e.situacao_evento_id
                         WHERE e.data_hora_inicio >= make_date(:ano, 1, 1) AND e.data_hora_inicio < make_date(:ano + 1, 1, 1)
                        """)
                        .param("o", c.internal())
                        .param("ano", year)
                        .query(
                                (rs, i) -> new int[]{
                                        rs.getInt(1),
                                        rs.getInt(2)
                                }
                        )
        .single();

        Double attendance = jdbc.sql("""
                        WITH reunioes AS (
                            SELECT e.id, e.data_hora_inicio::date AS data
                              FROM core.evento e
                              JOIN core.evento_orgao eo    ON eo.evento_id = e.id AND eo.orgao_id = :o
                              JOIN core.situacao_evento se ON se.id = e.situacao_evento_id AND se.nome LIKE 'Encerrada%'
                             WHERE e.data_hora_inicio >= make_date(:ano, 1, 1) AND e.data_hora_inicio < make_date(:ano + 1, 1, 1)
                        ), esperadas AS (
                            SELECT DISTINCT m.deputado_id, r.id AS evento_id
                              FROM reunioes r JOIN core.membro_orgao m
                                ON m.orgao_id = :o AND r.data BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date)
                        )
                        SELECT round(100.0 * count(p.deputado_id) / NULLIF(count(*), 0), 1)
                          FROM esperadas e
                          LEFT JOIN core.presenca_evento p ON p.evento_id = e.evento_id AND p.deputado_id = e.deputado_id
                        """)
                        .param("o", c.internal())
                        .param("ano", year)
                        .query((rs, i) -> rs.getObject(1) == null ? null : rs.getDouble(1))
                        .list()
        .getFirst();

        int waiting = jdbc.sql("SELECT count(*) FROM core.proposicao WHERE orgao_atual_id = :o")
                        .param("o", c.internal())
                        .query(Integer.class)
        .single();

        List<LegislativeBodyQueries.StalledProposal> stalled = jdbc.sql("""
                        SELECT pr.id_camara, tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa, pr.ultima_tramitacao_em,
                               extract(day FROM now() - pr.ultima_tramitacao_em)::bigint
                          FROM core.proposicao pr JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                         WHERE pr.orgao_atual_id = :o AND pr.ultima_tramitacao_em IS NOT NULL AND tp.pode_virar_norma
                         ORDER BY pr.ultima_tramitacao_em LIMIT 10
                        """)
                        .param("o", c.internal())
                        .query(
                                (rs, i) -> new LegislativeBodyQueries.StalledProposal(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getObject(4, LocalDateTime.class),
                                        rs.getLong(5)
                                )
                        )
        .list();

        return Optional.of(
                new LegislativeBodyQueries.Detail(
                        id,
                        c.acronym(),
                        c.name(),
                        c.nickname(),
                        c.kind(),
                        c.situation(),
                        c.house(),
                        c.room(),
                        year,
                        members,
                        meetings[0],
                        meetings[1],
                        attendance,
                        waiting,
                        stalled
                )
        );
    }

    @Override
    public Page<LegislativeBodyQueries.LegislativeEvent> events(LegislativeBodyQueries.LegislativeEventFilter f) {
        Map<String, Object> p = new HashMap<>();

        p.put("inicio", f.start());
        p.put("fim", f.end());
        p.put("orgao", emptyToNull(f.body()));
        p.put("tipo", emptyToNull(f.kind()));
        p.put("situacao", emptyToNull(f.situation()));

        String fromWhere = """
                  FROM core.evento e
                  LEFT JOIN core.tipo_evento te     ON te.id = e.tipo_evento_id
                  LEFT JOIN core.situacao_evento se ON se.id = e.situacao_evento_id
                 WHERE e.data_hora_inicio >= :inicio AND e.data_hora_inicio < CAST(:fim AS date) + 1
                   AND (CAST(:orgao AS text) IS NULL OR EXISTS (
                        SELECT 1 FROM core.evento_orgao eo JOIN core.orgao o ON o.id = eo.orgao_id
                         WHERE eo.evento_id = e.id AND upper(o.sigla) = upper(:orgao)))
                   AND (CAST(:tipo AS text) IS NULL OR core.normalizar(te.nome) LIKE '%' || core.normalizar(:tipo) || '%')
                   AND (CAST(:situacao AS text) IS NULL OR core.normalizar(se.nome) LIKE core.normalizar(:situacao) || '%')
                """;

        long total = jdbc.sql("SELECT count(*) " + fromWhere)
                        .params(p)
                        .query(Long.class)
        .single();

        p.put("limite", f.size());
        p.put("deslocamento", f.offset());

        List<LegislativeBodyQueries.LegislativeEvent> items = jdbc.sql("""
                        SELECT e.id_camara, e.data_hora_inicio, e.data_hora_fim, te.nome, se.nome, e.descricao, e.local,
                               ARRAY(SELECT o.sigla FROM core.evento_orgao eo JOIN core.orgao o ON o.id = eo.orgao_id
                                      WHERE eo.evento_id = e.id ORDER BY o.sigla),
                               e.url_documento_pauta
                        """ + fromWhere + " ORDER BY e.data_hora_inicio, e.id LIMIT :limite OFFSET :deslocamento")
                        .params(p)
                        .query(
                                (rs, i) -> new LegislativeBodyQueries.LegislativeEvent(
                                        rs.getInt(1),
                                        rs.getObject(2, LocalDateTime.class),
                                        rs.getObject(3, LocalDateTime.class),
                                        rs.getString(4),
                                        rs.getString(5),
                                        rs.getString(6),
                                        rs.getString(7),
                                        acronyms(rs.getArray(8)),
                                        rs.getString(9)
                                )
                        )
        .list();

        return new Page<>(items, f.page(), f.size(), total);
    }

    private static List<String> acronyms(Array a) throws java.sql.SQLException {
        return a == null ? List.of() : Arrays.asList((String[]) a.getArray());
    }
}
