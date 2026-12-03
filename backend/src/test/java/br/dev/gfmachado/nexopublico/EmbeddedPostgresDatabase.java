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
 * A real Postgres without Docker: the binaries come from Maven (io.zonky.test.postgres), with pg_trgm and unaccent.
 * The application receives the connection through a {@link JdbcConnectionDetails}, as it would with Testcontainers,
 * so the spring.datasource.hikari.* properties still apply and Flyway runs the migrations normally.
 */
public final class EmbeddedPostgresDatabase {

    private static final AtomicInteger DATABASES = new AtomicInteger();
    private static EmbeddedPostgres tests;

    private EmbeddedPostgresDatabase() {}

    /** Tests: a temporary server, one per JVM, and a new database for each Spring context. */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Tests {

        @Bean
        JdbcConnectionDetails embeddedPostgres() {
            return connection(testServer(), "teste_" + DATABASES.incrementAndGet());
        }
    }

    /**
     * Local app ({@link TestNexopublicoApplication}): the data persists between runs, because loading a legislative
     * term takes minutes. Fixed port to connect other tools (psql, DBeaver).
     * <p>
     * The data lives in {@link #DATA}, not in the tmpdir: on many Linux systems /tmp is a tmpfs, which lives in RAM,
     * is too small for several years of data loads and is lost on reboot. NEXO_DIRETORIO_DADOS changes the location.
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
            // "trust" authentication: ignored
            @Override public String getPassword() { return "postgres"; }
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
