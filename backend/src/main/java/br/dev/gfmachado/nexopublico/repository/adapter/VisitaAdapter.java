package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.model.Visitas;
import br.dev.gfmachado.nexopublico.core.port.VisitaPorta;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;

@Component
public class VisitaAdapter implements VisitaPorta {

    private final JdbcClient jdbc;

    public VisitaAdapter(JdbcClient jdbc) {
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
    public Visitas contagens(LocalDate hoje) {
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
                    return new Visitas(
                            new Visitas.Periodo(hoje, rs.getLong(1), rs.getLong(2)),
                            new Visitas.Periodo(semana, rs.getLong(3), rs.getLong(4)),
                            new Visitas.Periodo(mes, rs.getLong(5), rs.getLong(6)),
                            new Visitas.Periodo(ano, rs.getLong(7), rs.getLong(8)),
                            new Visitas.Periodo(desde, rs.getLong(9), rs.getLong(10)),
                            desde);
                }).single();
    }

    @Override
    public void apagarHashesAntesDe(LocalDate dia) {
        jdbc.sql("DELETE FROM controle.visita_hash WHERE dia < :dia").param("dia", dia).update();
    }
}
