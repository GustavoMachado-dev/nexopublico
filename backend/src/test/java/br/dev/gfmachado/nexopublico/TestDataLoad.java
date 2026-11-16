package br.dev.gfmachado.nexopublico;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.service.SynchronizationService;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.ChamberFile;
import br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization.LoadFileUsecase;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import javax.sql.DataSource;

/**
 * Test dataset, loaded once per Spring context (each context has its own database). The data is fictitious
 * (src/test/resources/fixtures/base.sql and arquivos-camara/):
 *   1. reference data, legislative proposals, events and voting events: plain SQL;
 *   2. parliamentary fronts and expenses: through the real ingestion path, downloading from {@link ChamberFileServer};
 *   3. activity summaries: through the real recalculation.
 */
@TestConfiguration(proxyBeanMethods = false)
class TestDataLoad {

    @Bean
    ApplicationRunner loadTestDatabase(DataSource dataSource, LoadFileUsecase files,
                                          SynchronizationService synchronization) {
        return args -> {
            ResourceDatabasePopulator sql = new ResourceDatabasePopulator(new ClassPathResource("fixtures/base.sql"));
            sql.setSqlScriptEncoding("UTF-8");
            sql.execute(dataSource);

            completed(files.execute(new LoadFileUsecase.Input(ChamberFile.FRENTES, null, false)));
            completed(files.execute(new LoadFileUsecase.Input(ChamberFile.FRENTES_DEPUTADOS, null, false)));
            completed(synchronization.loadExpenses(IntegrationTest.YEAR));
            completed(synchronization.recalculateSummaries(IntegrationTest.YEAR));
        };
    }

    private static void completed(DataLoadResultDTO result) {
        if (result.situation() != DataLoadResultDTO.Situation.CONCLUIDA) {
            throw new IllegalStateException("Carga da base de teste não concluiu: " + result);
        }
    }
}
