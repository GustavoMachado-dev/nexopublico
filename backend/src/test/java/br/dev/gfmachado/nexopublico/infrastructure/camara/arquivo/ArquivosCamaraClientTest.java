package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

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
class ArquivosCamaraClientTest {

    @TempDir Path bruto;

    private HttpServer servidor;
    private final AtomicReference<String> conteudo = new AtomicReference<>("a;b\n1;2\n");
    private String base;

    @BeforeEach
    void subir() throws IOException {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/arquivos/dados.csv", troca -> {
            byte[] corpo = conteudo.get().getBytes(StandardCharsets.UTF_8);
            troca.sendResponseHeaders(200, corpo.length);
            try (OutputStream out = troca.getResponseBody()) { out.write(corpo); }
        });
        servidor.createContext("/arquivos/sem-tamanho.csv", troca -> {
            troca.sendResponseHeaders(200, 0); // chunked: sem Content-Length
            try (OutputStream out = troca.getResponseBody()) { out.write(new byte[5_000]); }
        });
        servidor.createContext("/arquivos/redireciona.csv", troca -> {
            troca.getResponseHeaders().add("Location", "http://localhost:" + servidor.getAddress().getPort() + "/arquivos/dados.csv");
            troca.sendResponseHeaders(302, -1);
            troca.close();
        });
        servidor.start();
        base = "http://127.0.0.1:" + servidor.getAddress().getPort() + "/arquivos";
    }

    @AfterEach
    void parar() {
        servidor.stop(0);
    }

    private ArquivosCamaraClient cliente(DataSize maximo) {
        return new ArquivosCamaraClient(new ArquivoProperties(bruto, base, base + "/cota-{ano}.zip", Duration.ofSeconds(5), maximo));
    }

    @Test
    void arquivoAcimaDoTamanhoMaximoPeloContentLengthEhRecusado() {
        conteudo.set("x".repeat(2_000));
        assertThatThrownBy(() -> cliente(DataSize.ofBytes(1_000)).baixar(base + "/dados.csv", "teste"))
                .hasStackTraceContaining("acima do máximo");
        assertThat(arquivos("teste")).isEmpty();
    }

    @Test
    void arquivoSemContentLengthParaNoTamanhoMaximo() {
        assertThatThrownBy(() -> cliente(DataSize.ofBytes(1_000)).baixar(base + "/sem-tamanho.csv", "teste"))
                .hasStackTraceContaining("tamanho máximo");
        assertThat(arquivos("teste")).isEmpty();
    }

    @Test
    void redirecionamentoParaOutroHostEhRecusado() {
        assertThatThrownBy(() -> cliente(DataSize.ofMegabytes(1)).baixar(base + "/redireciona.csv", "teste"))
                .hasStackTraceContaining("redirecionado para fora");
    }

    @Test
    void guardaSoAsDuasVersoesMaisRecentes() throws Exception {
        ArquivosCamaraClient cliente = cliente(DataSize.ofMegabytes(1));
        Path ultima = null;
        for (int versao = 1; versao <= 4; versao++) {
            conteudo.set("a;b\n" + versao + ";2\n");
            ultima = cliente.baixar(base + "/dados.csv", "teste").caminho();
            Thread.sleep(20); // datas de modificação distintas
        }
        assertThat(arquivos("teste")).hasSize(2).contains(ultima);
        assertThat(Files.readString(ultima)).contains("4;2");
    }

    private List<Path> arquivos(String pasta) {
        Path dir = bruto.resolve(pasta);
        if (!Files.exists(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
