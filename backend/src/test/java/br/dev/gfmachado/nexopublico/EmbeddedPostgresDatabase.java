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

    private static final AtomicInteger BANCOS = new AtomicInteger();
    private static EmbeddedPostgres testes;

    private EmbeddedPostgresDatabase() {}

    /** Tests: servidor temporário, um por JVM, e um banco novo para cada contexto do Spring. */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Tests {

        @Bean
        JdbcConnectionDetails postgresEmbutido() {
            return conexao(servidorDeTestes(), "teste_" + BANCOS.incrementAndGet());
        }
    }

    /**
     * App local ({@link TestNexopublicoApplication}): os dados ficam entre execuções, porque a carga de uma
     * legislatura leva minutos. Porta fixa para conectar outras ferramentas (psql, DBeaver).
     * <p>
     * Os dados ficam em {@link #DADOS}, não no tmpdir: em muitos Linux o /tmp é um tmpfs, que mora na RAM, é
     * pequeno demais para vários anos de carga e se perde ao reiniciar. NEXO_DIRETORIO_DADOS muda o local.
     */
    @TestConfiguration(proxyBeanMethods = false)
    public static class Development {

        static final Path DADOS = Path.of(System.getenv().getOrDefault("NEXO_DIRETORIO_DADOS",
                Path.of(System.getProperty("user.home"), ".local", "share", "nexopublico").toString()));
        static final Path DIRETORIO = DADOS.resolve("pgdata");
        static final Path BRUTO = DADOS.resolve("bruto");
        static final int PORTA = 55432;

        @Bean(destroyMethod = "close")
        EmbeddedPostgres servidorDesenvolvimento() throws IOException {
            return EmbeddedPostgres.builder()
                    .setDataDirectory(DIRETORIO)
                    .setCleanDataDirectory(false)
                    .setPort(PORTA)
                    .start();
        }

        @Bean
        JdbcConnectionDetails postgresEmbutido(EmbeddedPostgres servidorDesenvolvimento) {
            return conexao(servidorDesenvolvimento, "nexopublico");
        }
    }

    private static synchronized EmbeddedPostgres servidorDeTestes() {
        if (testes == null) {
            try {
                testes = EmbeddedPostgres.builder().start();
            } catch (IOException e) {
                throw new UncheckedIOException("Falha ao iniciar o Postgres embutido", e);
            }
        }
        return testes;
    }

    private static JdbcConnectionDetails conexao(EmbeddedPostgres servidor, String banco) {
        criarSeNaoExistir(servidor, banco);
        String url = servidor.getJdbcUrl("postgres", banco);
        return new JdbcConnectionDetails() {
            @Override public String getUsername() { return "postgres"; }
            @Override public String getPassword() { return "postgres"; } // autenticação "trust": ignorada
            @Override public String getJdbcUrl() { return url; }
        };
    }

    private static void criarSeNaoExistir(EmbeddedPostgres servidor, String banco) {
        try (Connection c = servidor.getPostgresDatabase().getConnection(); Statement s = c.createStatement()) {
            var existe = s.executeQuery("SELECT 1 FROM pg_database WHERE datname = '" + banco + "'");
            if (!existe.next()) s.execute("CREATE DATABASE " + banco);
        } catch (SQLException e) {
            throw new IllegalStateException("Falha ao criar o banco " + banco, e);
        }
    }
}
