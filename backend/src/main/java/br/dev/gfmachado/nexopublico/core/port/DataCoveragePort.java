package br.dev.gfmachado.nexopublico.core.port;

import java.util.List;

/**
 * What the data load record ({@code controle.carga}) says the database already has, for the automatic repair and
 * the site notice (core/rule/DataCoverage).
 */
public interface DataCoveragePort {

    /** Years with a completed data load of the expense file, the last step with its own data in each annual load. */
    List<Integer> loadedYears();

    /** Legislative terms with a completed data load of the body memberships file, the per-term reference data. */
    List<Integer> loadedTerms();
}
