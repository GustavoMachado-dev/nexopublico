package br.dev.gfmachado.nexopublico.repository.adapter.query;

import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries;
import br.dev.gfmachado.nexopublico.core.model.query.DeputyQueries.Metrics;
import br.dev.gfmachado.nexopublico.core.model.query.Refs;
import br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Implements {@link br.dev.gfmachado.nexopublico.core.port.query.DeputyQueryPort} with projections
 * ({@code JdbcClient}): only the columns each read needs.
 */
@Component
public class DeputyQueryAdapter implements DeputyQueryPort {

    /** Party, state and status from each deputy's most recent record in the term. */
    static final String CURRENT_CTE = """
            atual AS (
                SELECT DISTINCT ON (m.deputado_id) m.deputado_id, m.partido_id, m.uf, m.situacao
                  FROM core.deputado_mandato m
                 WHERE m.legislatura_id = :leg
                 ORDER BY m.deputado_id, m.inicio DESC, m.id DESC
            )""";

    /** Metrics summed over the term's years. */
    static final String METRICS_CTE = """
            met AS (
                SELECT deputado_id,
                       sum(gasto_liquido) AS gasto, sum(lancamentos) AS lanc,
                       sum(votacoes_em_exercicio) AS vex, sum(votos_registrados) AS vreg,
                       sum(votos_com_orientacao_partido) AS op, sum(votos_fieis_ao_partido) AS fi,
                       sum(votos_com_orientacao_governo) AS og, sum(votos_alinhados_ao_governo) AS al,
                       sum(reunioes_como_membro) AS reu, sum(presencas_em_reunioes) AS preu,
                       sum(proposicoes_apresentadas) AS pa, sum(proposicoes_transformadas) AS pt
                  FROM leitura.resumo_deputado
                 WHERE legislatura_id = :leg
                 GROUP BY deputado_id
            )""";

    static final String METRIC_COLUMNS = """
            COALESCE(met.gasto, 0) AS gasto, COALESCE(met.lanc, 0) AS lanc, COALESCE(met.vex, 0) AS vex,
            COALESCE(met.vreg, 0) AS vreg, COALESCE(met.op, 0) AS op, COALESCE(met.fi, 0) AS fi,
            COALESCE(met.og, 0) AS og, COALESCE(met.al, 0) AS al, COALESCE(met.reu, 0) AS reu,
            COALESCE(met.preu, 0) AS preu, COALESCE(met.pa, 0) AS pa, COALESCE(met.pt, 0) AS pt""";

    private static final Map<DeputyQueries.SortOrder, String> SORT_EXPRESSIONS = Map.of(
            DeputyQueries.SortOrder.NAME, "core.normalizar(d.nome_parlamentar)",
            DeputyQueries.SortOrder.SPENDING, "COALESCE(met.gasto, 0)",
            DeputyQueries.SortOrder.ATTENDANCE, "met.vreg::float8 / NULLIF(met.vex, 0)",
            DeputyQueries.SortOrder.PARTY_LOYALTY, "met.fi::float8 / NULLIF(met.op, 0)",
            DeputyQueries.SortOrder.GOVERNMENT_ALIGNMENT, "met.al::float8 / NULLIF(met.og, 0)",
            DeputyQueries.SortOrder.PROPOSALS, "COALESCE(met.pa, 0)"
    );

    private static final String LIST_FILTER = """
             WHERE (CAST(:nome AS text) IS NULL
                    OR core.normalizar(d.nome_parlamentar) LIKE '%' || core.normalizar(:nome) || '%'
                    OR core.normalizar(d.nome_civil) LIKE '%' || core.normalizar(:nome) || '%')
               AND (CAST(:partido AS text) IS NULL OR upper(p.sigla) = upper(:partido))
               AND (CAST(:uf AS text) IS NULL OR a.uf = upper(:uf))
               AND (CAST(:sexo AS text) IS NULL OR d.sexo = upper(:sexo))
               AND (CAST(:exercicio AS boolean) IS NULL OR (a.situacao IN ('Exercício', 'Convocado')) = :exercicio)
            """;

    private final JdbcClient jdbc;

    public DeputyQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Page<DeputyQueries.Listing> list(DeputyQueries.Filter f) {
        Map<String, Object> p = new HashMap<>();

        p.put("leg", f.term());
        p.put("nome", emptyToNull(f.name()));
        p.put("partido", emptyToNull(f.party()));
        p.put("uf", emptyToNull(f.stateCode()));
        p.put("sexo", emptyToNull(f.sex()));
        p.put("exercicio", f.inOffice());

        String ctes = "WITH " + CURRENT_CTE + ", " + METRICS_CTE;

        String fromWhere = """
                 FROM atual a
                 JOIN core.deputado d ON d.id = a.deputado_id
                 LEFT JOIN core.partido p ON p.id = a.partido_id
                 LEFT JOIN met ON met.deputado_id = a.deputado_id
                """ + LIST_FILTER;

        long total = jdbc.sql(ctes + " SELECT count(*) " + fromWhere)
                        .params(p)
                        .query(Long.class)
        .single();

        String order = SORT_EXPRESSIONS.getOrDefault(
                f.order(),
                SORT_EXPRESSIONS.get(DeputyQueries.SortOrder.NAME)
        ) + (f.descending() ? " DESC" : " ASC") + " NULLS LAST, d.nome_parlamentar";

        p.put("limite", f.size());
        p.put("deslocamento", f.offset());

        List<DeputyQueries.Listing> items = jdbc.sql(ctes + """
                         SELECT d.id_camara, d.nome_parlamentar, p.sigla, a.uf, a.situacao,
                        """ + METRIC_COLUMNS + fromWhere
                        + " ORDER BY " + order + " LIMIT :limite OFFSET :deslocamento")
                        .params(p)
                        .query(
                                (rs, i) -> new DeputyQueries.Listing(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getString(5),
                                        metrics(rs),
                                        null
                                )
                        )
        .list();

        return new Page<>(
                withMonthlySpending(items, f.term()),
                f.page(),
                f.size(),
                total
        );
    }

    /**
     * Month-by-month spending of the latest year with data in the term, only for the deputies on the page (the
     * listing cards show the series in a mini chart).
     */
    private List<DeputyQueries.Listing> withMonthlySpending(List<DeputyQueries.Listing> items, int term) {
        if (items.isEmpty()) return items;

        Integer year = jdbc.sql("""
                            SELECT max(g.ano) FROM leitura.gasto_mensal g, core.legislatura l
                            WHERE l.id = :leg AND g.ano BETWEEN extract(year FROM l.data_inicio)::int AND extract(year FROM l.data_fim)::int
                        """)
                        .param("leg", term)
                        .query(Integer.class)
                        .optional()
        .orElse(null);

        if (year == null) return items;

        Map<Integer, long[]> byDeputy = new HashMap<>();

        jdbc.sql("""
                        SELECT d.id_camara, g.mes, sum(g.total_liquido)
                          FROM leitura.gasto_mensal g JOIN core.deputado d ON d.id = g.deputado_id
                         WHERE g.ano = :ano AND d.id_camara IN (:ids)
                         GROUP BY d.id_camara, g.mes
                        """)
                .param("ano", year)
                .param(
                        "ids",
                        items.stream()
                                .map(DeputyQueries.Listing::id)
                        .toList()
                )
        .query(rs -> {byDeputy.computeIfAbsent(rs.getInt(1), k -> new long[12])[rs.getInt(2) - 1] = rs.getLong(3);});

        return items.stream()
                .map(l -> {
                    long[] months = byDeputy.get(l.id());

                    return months == null ? l
                            : l.withMonthlySpending(
                                    new DeputyQueries.MonthlySpending(
                                            year,
                                            Arrays.stream(months)
                                                    .boxed()
                                            .toList()
                                    )
                            );
                })
        .toList();
    }

    @Override
    public DeputyQueries.Distribution distribution(int term) {
        // Same base and same filters as the Chamber medians (medians): each list comes in ascending order.
        return jdbc.sql("WITH " + CURRENT_CTE + ", " + METRICS_CTE + """
                        , base AS (SELECT met.* FROM atual a JOIN met ON met.deputado_id = a.deputado_id)
                        SELECT array_agg(gasto ORDER BY gasto) FILTER (WHERE lanc > 0),
                               array_agg(round(100.0 * vreg / vex, 1) ORDER BY 100.0 * vreg / vex) FILTER (WHERE vex > 0),
                               array_agg(round(100.0 * fi / op, 1) ORDER BY 100.0 * fi / op) FILTER (WHERE op > 0),
                               array_agg(round(100.0 * al / og, 1) ORDER BY 100.0 * al / og) FILTER (WHERE og > 0),
                               array_agg(round(100.0 * preu / reu, 1) ORDER BY 100.0 * preu / reu) FILTER (WHERE reu > 0),
                               array_agg(pa::numeric ORDER BY pa)
                          FROM base
                        """)
                .param("leg", term)
                .query(
                        (rs, i) -> new DeputyQueries.Distribution(
                                term,
                                longs(rs.getArray(1)),
                                doubles(rs.getArray(2)),
                                doubles(rs.getArray(3)),
                                doubles(rs.getArray(4)),
                                doubles(rs.getArray(5)),
                                doubles(rs.getArray(6))
                        )
                )
        .single();
    }

    private static List<Long> longs(Array a) throws SQLException {
        if (a == null) return List.of();

        return Arrays.stream((Object[]) a.getArray())
                .map(o -> ((Number) o).longValue())
        .toList();
    }

    private static List<Double> doubles(Array a) throws SQLException {
        if (a == null) return List.of();

        return Arrays.stream((Object[]) a.getArray())
                .map(o -> ((Number) o).doubleValue())
        .toList();
    }

    @Override
    public Optional<DeputyQueries.Profile> profile(int id, Integer requestedTerm) {
        Optional<Integer> internal = jdbc.sql("SELECT id FROM core.deputado WHERE id_camara = :id")
                        .param("id", id)
                        .query(Integer.class)
        .optional();

        if (internal.isEmpty()) return Optional.empty();

        int dep = internal.get();

        DeputyQueries.Mandate current = jdbc.sql("""
                        SELECT m.legislatura_id, p.sigla, p.id_camara, m.uf, m.situacao, m.condicao_eleitoral, m.inicio, m.fim
                          FROM core.deputado_mandato m LEFT JOIN core.partido p ON p.id = m.partido_id
                         WHERE m.deputado_id = :dep
                         ORDER BY m.inicio DESC, m.id DESC LIMIT 1
                        """)
                        .param("dep", dep)
                        .query(DeputyQueryAdapter::mandate)
                        .optional()
        .orElse(null);

        int term = requestedTerm != null ? requestedTerm
                        : current != null ? current.term()
                        : jdbc.sql("SELECT max(id) FROM core.legislatura")
                                .query(Integer.class)
                        .single();

        Metrics metrics = jdbc.sql("WITH " + METRICS_CTE + " SELECT " + METRIC_COLUMNS
                        + " FROM (SELECT :dep AS deputado_id) x LEFT JOIN met ON met.deputado_id = x.deputado_id")
                        .param("leg", term)
                        .param("dep", dep)
                        .query((rs, i) -> metrics(rs))
        .single();

        int fronts = jdbc.sql("""
                        SELECT count(*) FROM core.membro_frente mf JOIN core.frente f ON f.id = mf.frente_id
                         WHERE mf.deputado_id = :dep AND f.legislatura_id = :leg
                        """)
                        .param("dep", dep)
                        .param("leg", term)
                        .query(Integer.class)
        .single();

        int committees = jdbc.sql("""
                        SELECT count(DISTINCT orgao_id) FROM core.membro_orgao
                         WHERE deputado_id = :dep AND COALESCE(fim, 'infinity'::date) >= current_date
                        """)
                        .param("dep", dep)
                        .query(Integer.class)
        .single();

        int rapporteurships = jdbc.sql("SELECT count(*) FROM core.proposicao WHERE relator_atual_id = :dep")
                        .param("dep", dep)
                        .query(Integer.class)
        .single();

        final DeputyQueries.Mandate mandate = current;

        return jdbc.sql("""
                        SELECT id_camara, nome_parlamentar, nome_civil, sexo, data_nascimento, data_falecimento,
                               uf_nascimento, municipio_nascimento, email, url_website, redes_sociais,
                               legislatura_inicial, legislatura_final
                          FROM core.deputado WHERE id = :dep
                        """)
                .param("dep", dep)
                .query(
                        (rs, i) -> new DeputyQueries.Profile(
                                rs.getInt(1),
                                rs.getString(2),
                                rs.getString(3),
                                rs.getString(4),
                                rs.getObject(5, LocalDate.class),
                                rs.getObject(6, LocalDate.class),
                                rs.getString(7),
                                rs.getString(8),
                                rs.getString(9),
                                rs.getString(10),
                                items(rs.getArray(11)),
                                integerOrNull(rs, 12),
                                integerOrNull(rs, 13),
                                mandate,
                                term,
                                metrics,
                                fronts,
                                committees,
                                rapporteurships
                        )
                )
        .optional();
    }

    @Override
    public DeputyQueries.Medians medians(int term, String party) {
        return jdbc.sql("WITH " + CURRENT_CTE + ", " + METRICS_CTE + """
                        , base AS (
                            SELECT met.* FROM atual a
                              JOIN met ON met.deputado_id = a.deputado_id
                              LEFT JOIN core.partido p ON p.id = a.partido_id
                             WHERE CAST(:partido AS text) IS NULL OR upper(p.sigla) = upper(:partido)
                        )
                        SELECT percentile_cont(0.5) WITHIN GROUP (ORDER BY gasto) FILTER (WHERE lanc > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * vreg / vex) FILTER (WHERE vex > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * fi / op) FILTER (WHERE op > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * al / og) FILTER (WHERE og > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY 100.0 * preu / reu) FILTER (WHERE reu > 0),
                               percentile_cont(0.5) WITHIN GROUP (ORDER BY pa)
                          FROM base
                        """)
                .param("leg", term)
                .param("partido", emptyToNull(party))
                .query(
                        (rs, i) -> new DeputyQueries.Medians(
                                rs.getObject(1) == null ? null
                                        : Math.round(rs.getDouble(1)),
                                oneDecimal(rs, 2),
                                oneDecimal(rs, 3),
                                oneDecimal(rs, 4),
                                oneDecimal(rs, 5),
                                oneDecimal(rs, 6)
                        )
                )
        .single();
    }

    @Override
    public Page<DeputyQueries.Vote> votes(DeputyQueries.VoteFilter f) {
        Optional<Integer> internal = internalId(f.deputyId());

        if (internal.isEmpty()) return new Page<>(List.of(), f.page(), f.size(), 0);

        Map<String, Object> p = new HashMap<>();

        p.put("dep", internal.get());
        p.put("ano", f.year());
        p.put("divergencias", f.divergencesOnly());

        // The deputy's votes first (MATERIALIZED): with ORDER BY data + LIMIT, the planner would tend to scan
        // every voting event by date looking for the deputy's.
        String fromWhere = """
                  FROM meus v
                  JOIN core.votacao vt     ON vt.id = v.votacao_id AND vt.legislatura_id = v.legislatura_id
                  JOIN core.orgao o        ON o.id = vt.orgao_id
                  JOIN core.opcao_voto ov  ON ov.id = v.opcao_voto_id
                  LEFT JOIN leitura.votacao_partido vp ON vp.votacao_id = vt.id AND vp.partido_id = v.partido_id
                  LEFT JOIN core.opcao_voto ovp ON ovp.id = vp.orientacao_id
                  LEFT JOIN core.orientacao og  ON og.votacao_id = vt.id AND og.sigla = 'Governo'
                  LEFT JOIN core.opcao_voto ovg ON ovg.id = og.opcao_voto_id
                  LEFT JOIN core.proposicao pr  ON pr.id = vt.proposicao_objeto_id
                  LEFT JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                 WHERE (CAST(:ano AS integer) IS NULL
                        OR (vt.data >= make_date(:ano, 1, 1) AND vt.data < make_date(:ano + 1, 1, 1)))
                   AND (NOT :divergencias OR (ovp.nome IN ('Sim', 'Não') AND ov.nome <> ovp.nome))
                """;

        String mine = "WITH meus AS MATERIALIZED (SELECT * FROM core.voto WHERE deputado_id = :dep) ";

        long total = jdbc.sql(mine + "SELECT count(*) " + fromWhere)
                        .params(p)
                        .query(Long.class)
        .single();

        p.put("limite", f.size());
        p.put("deslocamento", f.offset());

        List<DeputyQueries.Vote> items = jdbc.sql(mine + """
                        SELECT vt.id_camara, vt.data, o.sigla, vt.descricao, pr.id_camara,
                               tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa,
                               ov.nome, ovp.nome, ovg.nome, vt.aprovacao
                        """ + fromWhere + " ORDER BY vt.data DESC, vt.data_hora_registro DESC NULLS LAST, vt.id DESC"
                        + " LIMIT :limite OFFSET :deslocamento")
                        .params(p)
                        .query(
                                (rs, i) -> new DeputyQueries.Vote(
                                        rs.getString(1),
                                        rs.getObject(2, LocalDate.class),
                                        rs.getString(3),
                                        rs.getString(4),
                                        proposalRef(rs, 5, 6, 7),
                                        rs.getString(8),
                                        rs.getString(9),
                                        rs.getString(10),
                                        (Boolean) rs.getObject(11)
                                )
                        )
        .list();

        return new Page<>(items, f.page(), f.size(), total);
    }

    @Override
    public Page<DeputyQueries.Authorship> authorships(DeputyQueries.AuthorshipFilter f) {
        Optional<Integer> internal = internalId(f.deputyId());

        if (internal.isEmpty()) return new Page<>(List.of(), f.page(), f.size(), 0);

        Map<String, Object> p = new HashMap<>();

        p.put("dep", internal.get());
        p.put("tipo", emptyToNull(f.kind()));
        p.put("proponente", f.proponentOnly());

        // The deputy's authorships first (MATERIALIZED), for the same reason as the vote list.
        String own = "WITH minhas AS MATERIALIZED (SELECT * FROM core.autoria WHERE deputado_id = :dep) ";

        String fromWhere = """
                  FROM minhas a
                  JOIN core.proposicao pr     ON pr.id = a.proposicao_id
                  JOIN core.tipo_proposicao tp ON tp.id = pr.tipo_proposicao_id
                  LEFT JOIN core.situacao_proposicao sp ON sp.id = pr.situacao_id
                 WHERE (CAST(:tipo AS text) IS NULL OR tp.sigla = upper(:tipo))
                   AND (CAST(:proponente AS boolean) IS NULL OR a.proponente = :proponente)
                """;

        long total = jdbc.sql(own + "SELECT count(*) " + fromWhere)
                        .params(p)
                        .query(Long.class)
        .single();

        p.put("limite", f.size());
        p.put("deslocamento", f.offset());

        List<DeputyQueries.Authorship> items = jdbc.sql(own + """
                        SELECT pr.id_camara, tp.sigla || ' ' || pr.numero || '/' || pr.ano, pr.ementa,
                               pr.data_apresentacao, sp.nome, a.proponente, a.ordem
                        """ + fromWhere
                        + " ORDER BY pr.data_apresentacao DESC, pr.id DESC LIMIT :limite OFFSET :deslocamento")
                        .params(p)
                        .query(
                                (rs, i) -> new DeputyQueries.Authorship(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getObject(4, LocalDateTime.class),
                                        rs.getString(5),
                                        rs.getBoolean(6),
                                        rs.getInt(7)
                                )
                        )
        .list();

        return new Page<>(items, f.page(), f.size(), total);
    }

    @Override
    public DeputyQueries.Activity activity(int id, int term) {
        List<DeputyQueries.BodyRole> bodies = jdbc.sql("""
                        SELECT o.id_camara, o.sigla, o.nome, m.titulo, m.inicio, m.fim
                          FROM core.membro_orgao m
                          JOIN core.orgao o       ON o.id = m.orgao_id
                          JOIN core.legislatura l ON l.id = :leg
                         WHERE m.deputado_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                           AND m.inicio <= l.data_fim AND COALESCE(m.fim, 'infinity'::date) >= l.data_inicio
                         ORDER BY m.fim IS NULL DESC, m.fim DESC, m.inicio DESC
                        """)
                        .param("id", id)
                        .param("leg", term)
                        .query(
                                (rs, i) -> new DeputyQueries.BodyRole(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4),
                                        rs.getObject(5, LocalDate.class),
                                        rs.getObject(6, LocalDate.class)
                                )
                        )
        .list();

        List<DeputyQueries.FrontMember> fronts = jdbc.sql("""
                        SELECT f.id_camara, f.titulo, mf.titulo, f.legislatura_id
                          FROM core.membro_frente mf JOIN core.frente f ON f.id = mf.frente_id
                         WHERE mf.deputado_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                           AND f.legislatura_id = :leg
                         ORDER BY mf.titulo = 'Coordenador' DESC, f.titulo
                        """)
                        .param("id", id)
                        .param("leg", term)
                        .query(
                                (rs, i) -> new DeputyQueries.FrontMember(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getInt(4)
                                )
                        )
        .list();

        int rapporteurships = jdbc.sql("""
                        SELECT count(*) FROM core.proposicao
                         WHERE relator_atual_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                        """)
                        .param("id", id)
                        .query(Integer.class)
        .single();

        return new DeputyQueries.Activity(bodies, fronts, rapporteurships);
    }

    @Override
    public List<DeputyQueries.Mandate> trajectory(int id) {
        return jdbc.sql("""
                        SELECT m.legislatura_id, p.sigla, p.id_camara, m.uf, m.situacao, m.condicao_eleitoral, m.inicio, m.fim
                          FROM core.deputado_mandato m LEFT JOIN core.partido p ON p.id = m.partido_id
                         WHERE m.deputado_id = (SELECT id FROM core.deputado WHERE id_camara = :id)
                         ORDER BY m.inicio, m.id
                        """)
                .param("id", id)
                .query(DeputyQueryAdapter::mandate)
        .list();
    }

    private Optional<Integer> internalId(int chamberId) {
        return jdbc.sql("SELECT id FROM core.deputado WHERE id_camara = :id")
                .param("id", chamberId)
                .query(Integer.class)
        .optional();
    }

    @Override
    public boolean exists(int id) {
        return jdbc.sql("SELECT EXISTS (SELECT 1 FROM core.deputado WHERE id_camara = :id)")
                .param("id", id)
                .query(Boolean.class)
        .single();
    }

    // ------------------------------------------------------------------------------------------------

    static Metrics metrics(ResultSet rs) throws SQLException {
        return new Metrics(
                rs.getLong("gasto"),
                rs.getInt("lanc"),
                rs.getInt("vex"),
                rs.getInt("vreg"),
                rs.getInt("op"),
                rs.getInt("fi"),
                rs.getInt("og"),
                rs.getInt("al"),
                rs.getInt("reu"),
                rs.getInt("preu"),
                rs.getInt("pa"),
                rs.getInt("pt")
        );
    }

    private static DeputyQueries.Mandate mandate(ResultSet rs, int i) throws SQLException {
        return new DeputyQueries.Mandate(
                rs.getInt(1),
                rs.getString(2),
                integerOrNull(rs, 3),
                rs.getString(4),
                rs.getString(5),
                rs.getString(6),
                rs.getObject(7, LocalDate.class),
                rs.getObject(8, LocalDate.class)
        );
    }

    static Refs.LegislativeProposalRef proposalRef(ResultSet rs, int id, int title, int synopsis) throws SQLException {
        Object value = rs.getObject(id);

        return value == null ? null
                : new Refs.LegislativeProposalRef(
                        rs.getInt(id),
                        rs.getString(title),
                        rs.getString(synopsis)
                );
    }

    private static Double oneDecimal(ResultSet rs, int column) throws SQLException {
        Object v = rs.getObject(column);

        return v == null ? null : Math.round(rs.getDouble(column) * 10) / 10.0;
    }

    private static List<String> items(Array array) throws SQLException {
        return array == null ? List.of() : Arrays.asList((String[]) array.getArray());
    }

    /** getObject returns Short for smallint: converts any number (or null) to Integer. */
    static Integer integerOrNull(ResultSet rs, int column) throws SQLException {
        Object v = rs.getObject(column);

        return v == null ? null : ((Number) v).intValue();
    }

    static String emptyToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
