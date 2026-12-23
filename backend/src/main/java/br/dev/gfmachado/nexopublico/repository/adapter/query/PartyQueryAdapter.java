package br.dev.gfmachado.nexopublico.repository.adapter.query;

import br.dev.gfmachado.nexopublico.core.model.query.PartyQueries;
import br.dev.gfmachado.nexopublico.core.port.query.PartyQueryPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static br.dev.gfmachado.nexopublico.repository.adapter.query.DeputyQueryAdapter.CURRENT_CTE;
import static br.dev.gfmachado.nexopublico.repository.adapter.query.DeputyQueryAdapter.integerOrNull;

/** Implements {@link br.dev.gfmachado.nexopublico.core.port.query.PartyQueryPort} with projections. */
@Component
public class PartyQueryAdapter implements PartyQueryPort {

    /** Plenary: cohesion and alignment only make sense where there is caucus guidance. */
    private static final int PLENARY = 180;

    private static final String QUERY = "WITH " + CURRENT_CTE + """
            , bancada AS (
                -- 'Fim de Mandato' é o estado terminal de quem concluiu o mandato: numa legislatura encerrada,
                -- é a situação do registro mais recente de cada deputado (não há mais 'Exercício'). Contá-lo
                -- mantém a bancada das legislaturas atuais (que não têm 'Fim de Mandato') e preenche as passadas.
                -- 'Convocado' é o suplente no lugar do titular: também em exercício.
                SELECT partido_id, count(*) FILTER (WHERE situacao IN ('Exercício', 'Convocado', 'Fim de Mandato')) AS n
                  FROM atual GROUP BY partido_id
            ), coesao AS (
                SELECT vp.partido_id, avg(abs(vp.sim - vp.nao)::float8 / (vp.sim + vp.nao)) AS rice
                  FROM leitura.votacao_partido vp
                  JOIN core.votacao vt ON vt.id = vp.votacao_id AND vt.legislatura_id = :leg
                  JOIN core.orgao o    ON o.id = vt.orgao_id AND o.id_camara = :plenario
                 WHERE vp.sim + vp.nao >= 3
                 GROUP BY vp.partido_id
            ), governo AS (
                SELECT vp.partido_id, count(*) AS comparadas,
                       count(*) FILTER (WHERE vp.orientacao_id = og.opcao_voto_id) AS alinhadas
                  FROM leitura.votacao_partido vp
                  JOIN core.votacao vt     ON vt.id = vp.votacao_id AND vt.legislatura_id = :leg
                  JOIN core.orientacao og  ON og.votacao_id = vt.id AND og.sigla = 'Governo'
                  JOIN core.opcao_voto ovg ON ovg.id = og.opcao_voto_id AND ovg.nome IN ('Sim', 'Não')
                  JOIN core.opcao_voto ovp ON ovp.id = vp.orientacao_id AND ovp.nome IN ('Sim', 'Não')
                 GROUP BY vp.partido_id
            ), gasto AS (
                SELECT g.partido_id, sum(g.total_liquido) AS total, count(DISTINCT g.deputado_id) AS deputados
                  FROM leitura.gasto_mensal g JOIN core.legislatura l ON l.id = :leg
                 WHERE make_date(g.ano, g.mes, 1) BETWEEN l.data_inicio AND l.data_fim
                 GROUP BY g.partido_id
            )
            SELECT p.id_camara, p.sigla, p.nome, COALESCE(b.n, 0), c.rice, COALESCE(gv.comparadas, 0),
                   COALESCE(gv.alinhadas, 0), COALESCE(ga.total, 0), COALESCE(ga.deputados, 0)
              FROM core.partido p
              LEFT JOIN bancada b  ON b.partido_id = p.id
              LEFT JOIN coesao c   ON c.partido_id = p.id
              LEFT JOIN governo gv ON gv.partido_id = p.id
              LEFT JOIN gasto ga   ON ga.partido_id = p.id
            """;

    private final JdbcClient jdbc;

    public PartyQueryAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<PartyQueries.Listing> list(int term) {
        return jdbc.sql(QUERY + " WHERE b.n > 0 OR c.rice IS NOT NULL ORDER BY COALESCE(b.n, 0) DESC, p.sigla")
                .param("leg", term)
                .param("plenario", PLENARY)
                .query(PartyQueryAdapter::listing)
        .list();
    }

    @Override
    public Optional<PartyQueries.Detail> detail(int id, int term) {
        Optional<PartyQueries.Listing> summary = jdbc.sql(QUERY + " WHERE p.id_camara = :id")
                        .param("leg", term)
                        .param("plenario", PLENARY)
                        .param("id", id)
                        .query(PartyQueryAdapter::listing)
        .optional();

        if (summary.isEmpty()) return Optional.empty();

        Object[] extras = jdbc.sql("SELECT numero_eleitoral, url_logo FROM core.partido WHERE id_camara = :id")
                        .param("id", id)
                        .query(
                                (rs, i) -> new Object[]{
                                        integerOrNull(rs, 1),
                                        rs.getString(2)
                                }
                        )
        .single();

        List<PartyQueries.Member> members = jdbc.sql("WITH " + CURRENT_CTE + """
                         SELECT d.id_camara, d.nome_parlamentar, a.uf, a.situacao
                           FROM atual a
                           JOIN core.deputado d ON d.id = a.deputado_id
                           JOIN core.partido p  ON p.id = a.partido_id
                          WHERE p.id_camara = :id
                          ORDER BY a.situacao IN ('Exercício', 'Convocado') DESC, d.nome_parlamentar
                        """)
                        .param("leg", term)
                        .param("id", id)
                        .query(
                                (rs, i) -> new PartyQueries.Member(
                                        rs.getInt(1),
                                        rs.getString(2),
                                        rs.getString(3),
                                        rs.getString(4)
                                )
                        )
        .list();

        String migrations = """
                WITH seq AS (
                    SELECT m.deputado_id, m.inicio, m.partido_id,
                           lag(m.partido_id) OVER (PARTITION BY m.deputado_id ORDER BY m.inicio, m.id) AS anterior
                      FROM core.deputado_mandato m WHERE m.legislatura_id = :leg
                ), alvo AS (SELECT id FROM core.partido WHERE id_camara = :id)
                SELECT d.id_camara, d.nome_parlamentar, outro.sigla, s.inicio
                  FROM seq s
                  JOIN core.deputado d ON d.id = s.deputado_id
                  LEFT JOIN core.partido outro ON outro.id = %s
                 WHERE s.anterior IS NOT NULL AND s.partido_id IS NOT NULL AND s.anterior <> s.partido_id
                   AND %s = (SELECT id FROM alvo)
                 ORDER BY s.inicio DESC
                """;

        List<PartyQueries.Migration> arrivals = jdbc.sql(migrations.formatted("s.anterior", "s.partido_id"))
                        .param("leg", term)
                        .param("id", id)
                        .query(PartyQueryAdapter::migration)
        .list();

        List<PartyQueries.Migration> departures = jdbc.sql(migrations.formatted("s.partido_id", "s.anterior"))
                        .param("leg", term)
                        .param("id", id)
                        .query(PartyQueryAdapter::migration)
        .list();

        List<PartyQueries.CaucusMonth> caucus = jdbc.sql("""
                        SELECT mes::date, (
                                 SELECT count(DISTINCT m.deputado_id) FROM core.deputado_mandato m
                                  WHERE m.partido_id = (SELECT id FROM core.partido WHERE id_camara = :id)
                                    AND m.situacao IN ('Exercício', 'Convocado')
                                    AND mes::date BETWEEN m.inicio AND COALESCE(m.fim, 'infinity'::date))
                          FROM core.legislatura l,
                               generate_series(date_trunc('month', l.data_inicio) + interval '1 month',
                                               LEAST(l.data_fim, current_date), interval '1 month') AS mes
                         WHERE l.id = :leg
                         ORDER BY mes
                        """)
                        .param("leg", term)
                        .param("id", id)
                        .query(
                                (rs, i) -> new PartyQueries.CaucusMonth(
                                        rs.getObject(1, LocalDate.class),
                                        rs.getInt(2)
                                )
                        )
        .list();

        return Optional.of(
                new PartyQueries.Detail(
                        summary.get(),
                        (Integer) extras[0],
                        (String) extras[1],
                        term,
                        members,
                        arrivals,
                        departures,
                        caucus
                )
        );
    }

    private static PartyQueries.Listing listing(ResultSet rs, int i) throws SQLException {
        Object rice = rs.getObject(5);

        return new PartyQueries.Listing(
                rs.getInt(1),
                rs.getString(2),
                rs.getString(3),
                rs.getInt(4),
                rice == null ? null
                        : Math.round(rs.getDouble(5) * 1000) / 1000.0,
                rs.getInt(6),
                rs.getInt(7),
                rs.getLong(8),
                rs.getInt(9)
        );
    }

    private static PartyQueries.Migration migration(ResultSet rs, int i) throws SQLException {
        return new PartyQueries.Migration(
                rs.getInt(1),
                rs.getString(2),
                rs.getString(3),
                rs.getObject(4, LocalDate.class)
        );
    }
}
