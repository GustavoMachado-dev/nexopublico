package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.port.DataCoveragePort;
import br.dev.gfmachado.nexopublico.core.rule.DataCoverage;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/**
 * Legislative terms and years the database should have and does not (core/rule/DataCoverage), from the data load
 * record. The automatic repair loads them one at a time; the site notice lists the missing years.
 */
@Component
public class FindMissingDataUsecase implements Usecase<LocalDate, DataCoverage.Gap> {

    private final DataCoveragePort coverage;

    /** Uses the data load record to know what is already loaded. */
    public FindMissingDataUsecase(DataCoveragePort coverage) {
        this.coverage = coverage;
    }

    /** What is missing on the given day (Brasília), newest first. */
    @Override
    public DataCoverage.Gap execute(LocalDate today) {
        return DataCoverage.missing(
            today,
            coverage.loadedTerms(),
            coverage.loadedYears()
        );
    }
}
