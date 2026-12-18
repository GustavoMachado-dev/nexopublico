package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.OriginsAndAccesses;
import br.dev.gfmachado.nexopublico.core.model.Visits;
import br.dev.gfmachado.nexopublico.core.rule.VisitOrigin;
import br.dev.gfmachado.nexopublico.core.port.VisitPort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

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
     * Registers the browser hash for the day.
     *
     * @return whether the hash is new on the day (a new visit)
     */
    @Override
    public boolean newBrowser(LocalDate day, byte[] hash) {
        // Concurrency is resolved by the key: of two equal hashes, only one is inserted.
        return jdbc.sql("""
                    INSERT INTO controle.visita_hash (dia, hash) VALUES (:dia, :hash)
                    ON CONFLICT DO NOTHING
                """)
                .param("dia", day)
                .param("hash", hash)
        .update() == 1;
    }

    /**
     * Adds each day's visits and page views to its row, in a transaction of its own: the batch is written whole or
     * not at all, and never joins a caller's transaction (a failed write returns the batch to memory).
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void accumulate(List<Increment> batch) {
        // One row per day in the batch: the upsert adds to the existing total.
        for (Increment i : batch) {
            jdbc.sql("""
                        INSERT INTO leitura.visitas_dia AS v (dia, visitas, paginas) VALUES (:dia, :visitas, :paginas)
                        ON CONFLICT (dia) DO UPDATE
                        SET visitas = v.visitas + EXCLUDED.visitas, paginas = v.paginas + EXCLUDED.paginas
                    """)
                    .param("dia", i.day())
                    .param("visitas", i.visits())
                    .param("paginas", i.pages())
            .update();
        }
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
