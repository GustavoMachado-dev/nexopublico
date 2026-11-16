package br.dev.gfmachado.nexopublico;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base class for integration tests: the whole application against a real Postgres
 * ({@link EmbeddedPostgresDatabase}), with the test dataset ({@link TestDataLoad}) and the Chamber's files served
 * locally ({@link ChamberFileServer}). No Docker and no internet. Subclasses with the same configuration share the
 * context and the database; therefore tests must not modify the dataset.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({EmbeddedPostgresDatabase.Tests.class, TestDataLoad.class, EmailCapture.class})
public abstract class IntegrationTest {

    /** Year of the test dataset's expenses and voting events. */
    public static final int YEAR = 2024;

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcClient jdbc;

    @DynamicPropertySource
    static void chamberFiles(DynamicPropertyRegistry registryEntry) {
        registryEntry.add("nexopublico.arquivos.url-base", () -> ChamberFileServer.url() + "/arquivos");
        registryEntry.add("nexopublico.arquivos.url-cota", () -> ChamberFileServer.url() + "/cotas/Ano-{ano}.csv.zip");
    }
}
