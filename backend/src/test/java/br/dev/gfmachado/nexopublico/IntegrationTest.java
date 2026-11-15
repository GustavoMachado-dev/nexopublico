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
 * Base dos testes de integração: a aplicação inteira contra um Postgres real ({@link EmbeddedPostgresDatabase}), com
 * a base de teste ({@link TestDataLoad}) e os arquivos da Câmara servidos localmente
 * ({@link ChamberFileServer}). Sem Docker e sem internet. As subclasses com a mesma configuração
 * compartilham o contexto e o banco; por isso os testes não devem alterar os dados da base.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({EmbeddedPostgresDatabase.Tests.class, TestDataLoad.class, EmailCapture.class})
public abstract class IntegrationTest {

    /** Ano das despesas e votações da base de teste. */
    public static final int YEAR = 2024;

    @Autowired protected MockMvc mvc;
    @Autowired protected JdbcClient jdbc;

    @DynamicPropertySource
    static void chamberFiles(DynamicPropertyRegistry registryEntry) {
        registryEntry.add("nexopublico.arquivos.url-base", () -> ChamberFileServer.url() + "/arquivos");
        registryEntry.add("nexopublico.arquivos.url-cota", () -> ChamberFileServer.url() + "/cotas/Ano-{ano}.csv.zip");
    }
}
