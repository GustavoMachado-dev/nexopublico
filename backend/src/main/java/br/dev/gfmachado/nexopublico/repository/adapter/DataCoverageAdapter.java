package br.dev.gfmachado.nexopublico.repository.adapter;

import br.dev.gfmachado.nexopublico.core.port.DataCoveragePort;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

import java.util.List;

/** Implements the coverage port from the data load record: a handful of rows, read by the repair and the notice. */
@Component
public class DataCoverageAdapter implements DataCoveragePort {

    private final JdbcClient jdbc;

    /** Uses the JDBC client to read the data load record. */
    public DataCoverageAdapter(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Years of the completed expense loads (LoadYearExpensesUsecase records the year as the reference start). */
    @Override
    public List<Integer> loadedYears() {
        return jdbc.sql("""
                    SELECT DISTINCT extract(year FROM referencia_inicio)::int
                      FROM controle.carga
                     WHERE recurso = 'despesas' AND status = 'CONCLUIDA' AND referencia_inicio IS NOT NULL
                """)
                .query(Integer.class)
        .list();
    }

    /** Terms of the completed body membership loads, read from the file name (orgaosDeputados-L57.csv). */
    @Override
    public List<Integer> loadedTerms() {
        return jdbc.sql("""
                    SELECT DISTINCT substring(origem FROM '-L([0-9]+)\\.csv$')::int
                      FROM controle.carga
                     WHERE recurso = 'orgaos_deputados' AND status = 'CONCLUIDA' AND origem ~ '-L[0-9]+\\.csv$'
                """)
                .query(Integer.class)
        .list();
    }
}
