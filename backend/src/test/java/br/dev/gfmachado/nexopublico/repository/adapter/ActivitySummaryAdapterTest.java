package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.IntegrationTest;
import br.dev.gfmachado.nexopublico.core.port.ActivitySummaryPort;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;

/** Attendance: a mandate the Chamber's history left open does not become 0% in a year with no activity at all. */
@Transactional
class ActivitySummaryAdapterTest extends IntegrationTest {

    @Autowired ActivitySummaryPort summaries;

    @Test
    void deputyWithoutVoteOrAttendanceInYearIsExcludedFromDenominator() {
        int load = jdbc.sql("SELECT min(id) FROM controle.carga")
                .query(Integer.class)
        .single();

        int term = jdbc.sql("SELECT id FROM core.legislatura WHERE make_date(:ano, 7, 1) BETWEEN data_inicio AND data_fim")
                .param("ano", YEAR)
                .query(Integer.class)
        .single();

        int deputy = jdbc.sql("""
                    INSERT INTO core.deputado (id_camara, nome_parlamentar, carga_id) VALUES (999001, 'Mandato aberto', :carga)
                    RETURNING id
                """)
                .param("carga", load)
                .query(Integer.class)
        .single();

        jdbc.sql("""
                    INSERT INTO core.deputado_mandato (deputado_id, legislatura_id, uf, situacao, inicio)
                    VALUES (:deputado, :legislatura, 'SP', 'Exercício', make_date(:ano, 1, 1))
                """)
                .param("deputado", deputy)
                .param("legislatura", term)
                .param("ano", YEAR)
        .update();

        summaries.recalculateAttendanceAndOutput(YEAR);

        Integer expectedEntries = jdbc.sql("SELECT votacoes_em_exercicio FROM leitura.resumo_deputado WHERE deputado_id = :d AND ano = :ano")
                .param("d", deputy)
                .param("ano", YEAR)
                .query(Integer.class)
                .optional()
        .orElse(0);

        assertThat(expectedEntries)
        .isZero();

        // Deputies who voted keep their expected voting events.
        assertThat(jdbc.sql("SELECT count(*) FROM leitura.resumo_deputado WHERE ano = :ano AND votacoes_em_exercicio > 0 AND votos_registrados > 0")
                    .param("ano", YEAR)
                    .query(Integer.class)
            .single()
        )
        .isPositive();
    }
}
