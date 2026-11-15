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

@Component
public class VisitAdapter implements VisitPort {

    private final JdbcClient jdbc;

    public VisitAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean registrar(LocalDate dia, byte[] hash, boolean aceitarVisitaNova) {
        // Um comando só: o hash novo vira visita; toda chamada é uma página vista. Concorrência resolvida pelas chaves.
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
                .param("dia", dia)
                .param("hash", hash)
                .param("aceitar", aceitarVisitaNova)
                .query(Boolean.class).single();
    }

    @Override
    public Visits contagens(LocalDate hoje) {
        LocalDate semana = hoje.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate mes = hoje.withDayOfMonth(1);
        LocalDate ano = hoje.withDayOfYear(1);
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
                .param("hoje", hoje).param("semana", semana).param("mes", mes).param("ano", ano)
                .query((rs, i) -> {
                    LocalDate desde = rs.getObject(11, LocalDate.class);
                    return new Visits(
                            new Visits.DatePeriod(hoje, rs.getLong(1), rs.getLong(2)),
                            new Visits.DatePeriod(semana, rs.getLong(3), rs.getLong(4)),
                            new Visits.DatePeriod(mes, rs.getLong(5), rs.getLong(6)),
                            new Visits.DatePeriod(ano, rs.getLong(7), rs.getLong(8)),
                            new Visits.DatePeriod(desde, rs.getLong(9), rs.getLong(10)),
                            desde);
                }).single();
    }

    @Override
    public void registrarOrigem(LocalDate dia, String tipo, String origem, int tetoOrigens) {
        // O teto é conferido no próprio INSERT; duas visitas simultâneas podem passá-lo em uma, o que não importa.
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
                .param("dia", dia).param("tipo", tipo).param("origem", origem).param("teto", tetoOrigens)
                .param("direta", VisitOrigin.DIRETA).param("outras", VisitOrigin.OUTRAS)
                .update();
    }

    @Override
    public List<OriginsAndAccesses.Origin> origens(LocalDate inicio, LocalDate fim, int minimo) {
        return jdbc.sql("""
                        WITH soma AS (
                            SELECT tipo, origem, sum(visitas) AS visitas FROM leitura.origens_dia
                             WHERE dia BETWEEN :inicio AND :fim GROUP BY tipo, origem
                        )
                        SELECT tipo, CASE WHEN origem <> :direta AND visitas < :minimo THEN :outras ELSE origem END AS o,
                               sum(visitas)
                          FROM soma GROUP BY tipo, o ORDER BY tipo, sum(visitas) DESC, o
                        """)
                .param("inicio", inicio).param("fim", fim).param("minimo", minimo)
                .param("direta", VisitOrigin.DIRETA).param("outras", VisitOrigin.OUTRAS)
                .query((rs, i) -> new OriginsAndAccesses.Origin(rs.getString(1), rs.getString(2), rs.getLong(3)))
                .list();
    }

    @Override
    public void apagarHashesAntesDe(LocalDate dia) {
        jdbc.sql("DELETE FROM controle.visita_hash WHERE dia < :dia").param("dia", dia).update();
    }
}
