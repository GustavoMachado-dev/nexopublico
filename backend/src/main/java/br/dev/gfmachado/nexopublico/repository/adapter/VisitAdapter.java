package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.Visits;
import br.dev.gfmachado.nexopublico.core.rule.VisitOrigin;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;

/** Implements the visit port: daily hashed visits, counts and origins, and the cleanup of old hashes. */
@Component
public class VisitAdapter implements VisitPort {

    private final JdbcClient jdbc;

    /** Uses the JDBC client to write and read the visits. */
    public VisitAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Counts a page view and, when the hash is new on the day and new visits are accepted, a visit.
     *
     * @return whether a new visit was counted
     */
    @Override
    public boolean register(LocalDate day, byte[] hash, boolean acceptNewVisit) {
        // A single command: a new hash becomes a visit; every call is a page view. Concurrency is
        // resolved by the keys.
        return jdbc.sql("""
                    WITH novo AS (
                        INSERT INTO controle.visita_hash (dia, hash) SELECT :dia, :hash WHERE :aceitar
                        ON CONFLICT DO NOTHING RETURNING 1
                    ), contagem AS (
                        INSERT INTO leitura.visitas_dia AS v (dia, visitas, paginas)
                        VALUES (:dia, (SELECT count(*) FROM novo), 1)
                        ON CONFLICT (dia) DO UPDATE SET visitas = v.visitas + EXCLUDED.visitas, paginas = v.paginas + 1
                    )
                    SELECT EXISTS (SELECT 1 FROM novo)
                """)
                .param("dia", day)
                .param("hash", hash)
                .param("aceitar", acceptNewVisit)
                .query(Boolean.class)
        .single();
    }

    /** Visits and page views of today, the current week, month and year, and the total since the first day. */
    @Override
    public Visits counts(LocalDate today) {
        LocalDate week = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate month = today.withDayOfMonth(1);
        LocalDate year = today.withDayOfYear(1);

        return jdbc.sql("""
                    SELECT coalesce(sum(visitas) FILTER (WHERE dia = :hoje), 0),
                           coalesce(sum(paginas) FILTER (WHERE dia = :hoje), 0),
                           coalesce(sum(visitas) FILTER (WHERE dia BETWEEN :semana AND :hoje), 0),
                           coalesce(sum(paginas) FILTER (WHERE dia BETWEEN :semana AND :hoje), 0),
                           coalesce(sum(visitas) FILTER (WHERE dia BETWEEN :mes AND :hoje), 0),
                           coalesce(sum(paginas) FILTER (WHERE dia BETWEEN :mes AND :hoje), 0),
                           coalesce(sum(visitas) FILTER (WHERE dia BETWEEN :ano AND :hoje), 0),
                           coalesce(sum(paginas) FILTER (WHERE dia BETWEEN :ano AND :hoje), 0),
                           coalesce(sum(visitas), 0), coalesce(sum(paginas), 0), min(dia)
                      FROM leitura.visitas_dia
                """)
                .param("hoje", today)
                .param("semana", week)
                .param("mes", month)
                .param("ano", year)
                .query(
                    (rs, i) -> {
                        LocalDate since = rs.getObject(11, LocalDate.class);

                        return new Visits(
                            new Visits.DatePeriod(
                                today,
                                rs.getLong(1),
                                rs.getLong(2)
                            ),
                            new Visits.DatePeriod(
                                week,
                                rs.getLong(3),
                                rs.getLong(4)
                            ),
                            new Visits.DatePeriod(
                                month,
                                rs.getLong(5),
                                rs.getLong(6)
                            ),
                            new Visits.DatePeriod(
                                year,
                                rs.getLong(7),
                                rs.getLong(8)
                            ),
                            new Visits.DatePeriod(
                                since,
                                rs.getLong(9),
                                rs.getLong(10)
                            ),
                            since
                        );
                    }
                )
        .single();
    }

    /**
     * Adds one visit to the origin under the page kind; above {@code originsCap} distinct origins on
     * the day, a new origin counts under "outras".
     */
    @Override
    public void recordOrigin(LocalDate day, String kind, String origin, int originsCap) {
        // The cap is checked in the INSERT itself; two concurrent visits may exceed it by one, which does
        // not matter.
        jdbc.sql("""
                    INSERT INTO leitura.origens_dia AS o (dia, tipo, origem, visitas)
                    SELECT :dia, :tipo,
                           CASE WHEN :origem IN (:direta, :outras)
                                  OR EXISTS (SELECT 1 FROM leitura.origens_dia
                                              WHERE dia = :dia AND tipo = :tipo AND origem = :origem)
                                  OR (SELECT count(*) FROM leitura.origens_dia WHERE dia = :dia AND tipo = :tipo) < :teto
                                THEN :origem ELSE :outras END,
                           1
                    ON CONFLICT (dia, tipo, origem) DO UPDATE SET visitas = o.visitas + 1
                """)
                .param("dia", day)
                .param("tipo", kind)
                .param("origem", origin)
                .param("teto", originsCap)
                .param("direta", VisitOrigin.DIRECT)
                .param("outras", VisitOrigin.OTHERS)
        .update();
    }

    /**
     * Visits per kind and origin in the period; an origin below {@code min} visits counts under
     * "outras", except the direct one.
     */
    @Override
    public List<OriginsAndAccesses.Origin> origins(LocalDate start, LocalDate end, int min) {
        return jdbc.sql("""
                    WITH soma AS (
                        SELECT tipo, origem, sum(visitas) AS visitas FROM leitura.origens_dia
                         WHERE dia BETWEEN :inicio AND :fim GROUP BY tipo, origem
                    )
                    SELECT tipo, CASE WHEN origem <> :direta AND visitas < :minimo THEN :outras ELSE origem END AS o,
                           sum(visitas)
                      FROM soma GROUP BY tipo, o ORDER BY tipo, sum(visitas) DESC, o
                """)
                .param("inicio", start)
                .param("fim", end)
                .param("minimo", min)
                .param("direta", VisitOrigin.DIRECT)
                .param("outras", VisitOrigin.OTHERS)
                .query(
                    (rs, i) -> new OriginsAndAccesses.Origin(
                        rs.getString(1),
                        rs.getString(2),
                        rs.getLong(3)
                    )
                )
        .list();
    }

    /** Deletes the visit hashes of the days before {@code day}. */
    @Override
    public void deleteHashesBefore(LocalDate day) {
        jdbc.sql("DELETE FROM controle.visita_hash WHERE dia < :dia")
                .param("dia", day)
        .update();
    }
}
