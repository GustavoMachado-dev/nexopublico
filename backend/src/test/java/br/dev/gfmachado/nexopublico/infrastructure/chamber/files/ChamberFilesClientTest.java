package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.util.unit.DataSize;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Proteções do download: tamanho máximo, redirecionamento para fora e versões guardadas. */
class ChamberFilesClientTest {

    @TempDir Path raw;

    private HttpServer server;
    private final AtomicReference<String> content = new AtomicReference<>("a;b\n1;2\n");
    private String base;

    @BeforeEach
    void startUp() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/arquivos/dados.csv", change -> {
            byte[] body = content.get().getBytes(StandardCharsets.UTF_8);
            change.sendResponseHeaders(200, body.length);
            try (OutputStream out = change.getResponseBody()) { out.write(body); }
        });
        server.createContext("/arquivos/sem-tamanho.csv", change -> {
            change.sendResponseHeaders(200, 0); // chunked: sem Content-Length
            try (OutputStream out = change.getResponseBody()) { out.write(new byte[5_000]); }
        });
        server.createContext("/arquivos/redireciona.csv", change -> {
            change.getResponseHeaders().add("Location", "http://localhost:" + server.getAddress().getPort() + "/arquivos/dados.csv");
            change.sendResponseHeaders(302, -1);
            change.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort() + "/arquivos";
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private ChamberFilesClient client(DataSize maximo) {
        return new ChamberFilesClient(new FileProperties(raw, base, base + "/cota-{ano}.zip", Duration.ofSeconds(5), maximo));
    }

    @Test
    void fileAboveMaxSizeByContentLengthIsRejected() {
        content.set("x".repeat(2_000));
        assertThatThrownBy(() -> client(DataSize.ofBytes(1_000)).download(base + "/dados.csv", "teste"))
                .hasStackTraceContaining("acima do máximo");
        assertThat(arquivos("teste")).isEmpty();
    }

    @Test
    void fileWithoutContentLengthStopsAtMaxSize() {
        assertThatThrownBy(() -> client(DataSize.ofBytes(1_000)).download(base + "/sem-tamanho.csv", "teste"))
                .hasStackTraceContaining("tamanho máximo");
        assertThat(arquivos("teste")).isEmpty();
    }

    @Test
    void redirectToOtherHostIsRejected() {
        assertThatThrownBy(() -> client(DataSize.ofMegabytes(1)).download(base + "/redireciona.csv", "teste"))
                .hasStackTraceContaining("redirecionado para fora");
    }

    @Test
    void keepsOnlyTwoLatestVersions() throws Exception {
        ChamberFilesClient client = client(DataSize.ofMegabytes(1));
        Path last = null;
        for (int version = 1; version <= 4; version++) {
            content.set("a;b\n" + version + ";2\n");
            last = client.download(base + "/dados.csv", "teste").caminho();
            Thread.sleep(20); // datas de modificação distintas
        }
        assertThat(arquivos("teste")).hasSize(2).contains(last);
        assertThat(Files.readString(last)).contains("4;2");
    }

    private List<Path> arquivos(String folder) {
        Path dir = raw.resolve(folder);
        if (!Files.exists(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
