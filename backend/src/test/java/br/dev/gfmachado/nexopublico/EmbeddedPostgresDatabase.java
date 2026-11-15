package br.dev.gfmachado.nexopublico;

import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Postgres de verdade sem Docker: os binários vêm do Maven (io.zonky.test.postgres), com pg_trgm e unaccent.
 * A aplicação recebe a conexão por um {@link JdbcConnectionDetails}, como faria com o Testcontainers, então as
 * propriedades spring.datasource.hikari.* continuam valendo e o Flyway aplica as migrações normalmente.
 */
public final class EmbeddedPostgresDatabase {

    private static final AtomicInteger DATABASES = new AtomicInteger();
    private static EmbeddedPostgres tests;

    private EmbeddedPostgresDatabase() {}

    /** Tests: servidor temporário, um por JVM, e um banco novo para cada contexto do Spring. */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Tests {

        @Bean
        JdbcConnectionDetails embeddedPostgres() {
            return connection(testServer(), "teste_" + DATABASES.incrementAndGet());
        }
    }

    /**
     * App local ({@link TestNexopublicoApplication}): os dados ficam entre execuções, porque a carga de uma
     * legislatura leva minutos. Porta fixa para conectar outras ferramentas (psql, DBeaver).
     * <p>
     * Os dados ficam em {@link #DATA}, não no tmpdir: em muitos Linux o /tmp é um tmpfs, que mora na RAM, é
     * pequeno demais para vários anos de carga e se perde ao reiniciar. NEXO_DIRETORIO_DADOS muda o local.
     */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Development {

        static final Path DATA = Path.of(System.getenv().getOrDefault("NEXO_DIRETORIO_DADOS",
                Path.of(System.getProperty("user.home"), ".local", "share", "nexopublico").toString()));
        static final Path DIRECTORY = DATA.resolve("pgdata");
        static final Path RAW = DATA.resolve("bruto");
        static final int PORT = 55432;

        @Bean(destroyMethod = "close")
        EmbeddedPostgres developmentServer() throws IOException {
            return EmbeddedPostgres.builder()
                    .setDataDirectory(DIRECTORY)
                    .setCleanDataDirectory(false)
                    .setPort(PORT)
                    .start();
        }

        @Bean
        JdbcConnectionDetails embeddedPostgres(EmbeddedPostgres developmentServer) {
            return connection(developmentServer, "nexopublico");
        }
    }

    private static synchronized EmbeddedPostgres testServer() {
        if (tests == null) {
            try {
                tests = EmbeddedPostgres.builder().start();
            } catch (IOException e) {
                throw new UncheckedIOException("Falha ao iniciar o Postgres embutido", e);
            }
        }
        return tests;
    }

    private static JdbcConnectionDetails connection(EmbeddedPostgres server, String database) {
        createIfMissing(server, database);
        String url = server.getJdbcUrl("postgres", database);
        return new JdbcConnectionDetails() {
            @Override public String getUsername() { return "postgres"; }
            @Override public String getPassword() { return "postgres"; } // autenticação "trust": ignorada
            @Override public String getJdbcUrl() { return url; }
        };
    }

    private static void createIfMissing(EmbeddedPostgres server, String database) {
        try (Connection c = server.getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
            var exists = s.executeQuery("SELECT 1 FROM pg_database WHERE datname = '" + database + "'");
            if (!exists.next()) s.execute("CREATE DATABASE " + database);
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao criar o banco " + database, e);
        }
    }
}
