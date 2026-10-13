package br.dev.gfmachado.nexopublico.infrastructure.camara.arquivo;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Optional;

/**
 * Baixa os arquivos em massa da Câmara (https://dadosabertos.camara.leg.br/arquivos) para
 * {@code diretorioBruto/<pasta>/}, com o hash no nome. Os arquivos do ano corrente são regenerados
 * diariamente pela Câmara.
 *
 * O servidor da Câmara encerra conexões longas (~18 s ou ~46 MB), então arquivos grandes nunca chegam
 * numa só requisição. O download é retomado de onde parou com HTTP Range, até {@value #TENTATIVAS}
 * vezes; o If-Range com o ETag garante que, se o arquivo mudar no meio, ele recomeça do zero.
 */
@Component
@EnableConfigurationProperties(ArquivoProperties.class)
public class ArquivosCamaraClient {

    static final int TENTATIVAS = 20;
    private static final Logger log = LoggerFactory.getLogger(ArquivosCamaraClient.class);

    private final ArquivoProperties properties;
    private final HttpClient http;

    public ArquivosCamaraClient(ArquivoProperties properties) {
        this.properties = properties;
        // HTTP/1.1: no HTTP/2 o servidor encerra downloads grandes com RST_STREAM, sem permitir retomada.
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /** URL completa de um arquivo a partir do caminho relativo (ex.: "votacoes/csv/votacoes-2024.csv"). */
    public String url(String caminhoRelativo) {
        return properties.urlBase().replaceAll("/+$", "") + "/" + caminhoRelativo;
    }

    /**
     * @param url   URL completa do arquivo.
     * @param pasta Subpasta local (ex.: "votacoes").
     * @throws ArquivoIndisponivelException se o servidor responder 404 (ex.: ano ainda sem arquivo).
     */
    public ArquivoBaixado baixar(String url, String pasta) {
        Path temporario = null;
        try {
            Path destinoPasta = Files.createDirectories(properties.diretorioBruto().resolve(pasta));
            String nome = url.substring(url.lastIndexOf('/') + 1);
            temporario = Files.createTempFile(destinoPasta, nome + "-", ".part");
            baixarComRetomada(url, temporario);

            byte[] hash = sha256(temporario);
            int ponto = nome.indexOf('.');
            String base = ponto > 0 ? nome.substring(0, ponto) : nome;
            String extensao = ponto > 0 ? nome.substring(ponto) : "";
            Path destino = destinoPasta.resolve(base + "-" + HexFormat.of().formatHex(hash, 0, 6) + extensao);
            Files.move(temporario, destino, StandardCopyOption.REPLACE_EXISTING);
            return new ArquivoBaixado(url, destino, hash);
        } catch (IOException e) {
            apagar(temporario);
            throw new UncheckedIOException("Falha ao baixar " + url, e);
        } catch (RuntimeException e) {
            apagar(temporario);
            throw e;
        }
    }

    private void baixarComRetomada(String url, Path arquivo) throws IOException {
        long recebidos = 0;
        Long total = null;
        String etag = null;

        for (int tentativa = 1; ; tentativa++) {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).timeout(properties.timeout()).GET();
            if (recebidos > 0) {
                request.header("Range", "bytes=" + recebidos + "-");
                if (etag != null) request.header("If-Range", etag);
            }
            HttpResponse<InputStream> response;
            try {
                response = enviar(request.build());
            } catch (IOException e) {
                if (tentativa >= TENTATIVAS) throw e;
                log.info("Conexão com {} falhou ({}); nova tentativa", url, e.toString());
                continue;
            }
            int status = response.statusCode();

            if (status == 404) {
                response.body().close();
                throw new ArquivoIndisponivelException(url, status);
            }
            if (status != 200 && status != 206) {
                response.body().close();
                throw new IOException("Download de " + url + " respondeu HTTP " + status);
            }
            if (status == 200) {
                // Primeira requisição, ou o arquivo mudou no servidor (If-Range): recomeça do zero.
                recebidos = 0;
                total = response.headers().firstValueAsLong("Content-Length").stream().boxed().findFirst().orElse(null);
                etag = response.headers().firstValue("ETag").orElse(null);
            } else if (total == null) {
                total = totalDoContentRange(response).orElse(null);
            }

            OpenOptions modo = status == 200 ? OpenOptions.SUBSTITUIR : OpenOptions.ACRESCENTAR;
            try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(arquivo, modo.opcoes)) {
                in.transferTo(out);
            } catch (IOException e) {
                recebidos = Files.size(arquivo);
                if (tentativa >= TENTATIVAS) throw e;
                log.info("Download de {} interrompido em {} de {} bytes; retomando (tentativa {})",
                        url, recebidos, total, tentativa + 1);
                continue;
            }
            recebidos = Files.size(arquivo);
            if (total == null || recebidos >= total) return;
            if (tentativa >= TENTATIVAS) throw new IOException("Download incompleto: " + recebidos + " de " + total);
        }
    }

    private HttpResponse<InputStream> enviar(HttpRequest request) throws IOException {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Download interrompido: " + request.uri(), e);
        }
    }

    /** "bytes 50000000-98473105/98473106" → 98473106. */
    private static Optional<Long> totalDoContentRange(HttpResponse<?> response) {
        return response.headers().firstValue("Content-Range")
                .map(v -> v.substring(v.lastIndexOf('/') + 1).trim())
                .filter(v -> v.matches("\\d+"))
                .map(Long::valueOf);
    }

    private static byte[] sha256(Path arquivo) throws IOException {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(arquivo)) {
                byte[] buffer = new byte[1 << 16];
                for (int n; (n = in.read(buffer)) > 0; ) sha.update(buffer, 0, n);
            }
            return sha.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void apagar(Path arquivo) {
        if (arquivo == null) return;
        try {
            Files.deleteIfExists(arquivo);
        } catch (IOException ignorada) {
            // arquivo parcial em pasta temporária
        }
    }

    private enum OpenOptions {
        SUBSTITUIR(StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE),
        ACRESCENTAR(StandardOpenOption.CREATE, StandardOpenOption.APPEND);

        final StandardOpenOption[] opcoes;

        OpenOptions(StandardOpenOption... opcoes) {
            this.opcoes = opcoes;
        }
    }

    /** O arquivo não existe (ex.: ano ainda sem dados). */
    public static class ArquivoIndisponivelException extends RuntimeException {
        private final int status;

        public ArquivoIndisponivelException(String url, int status) {
            super("Download de " + url + " respondeu HTTP " + status);
            this.status = status;
        }

        public int status() { return status; }
    }
}
