package br.dev.gfmachado.nexopublico.infrastructure.chamber.files;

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
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Baixa os arquivos em massa da Câmara (https://dadosabertos.camara.leg.br/arquivos) para
 * {@code diretorioBruto/<folder>/}, com o hash no nome. Os arquivos do ano corrente são regenerados
 * diariamente pela Câmara.
 *
 * O servidor da Câmara encerra conexões longas (~18 s ou ~46 MB), então arquivos grandes nunca chegam
 * numa só requisição. O download é retomado de onde parou com HTTP Range, até {@value #TENTATIVAS}
 * vezes; o If-Range com o ETag garante que, se o arquivo mudar no meio, ele recomeça do zero.
 *
 * Proteções: um arquivo maior que {@code maxSize} é recusado (pelo Content-Length ou durante a cópia); um
 * redirecionamento para fora dos hosts configurados é recusado; de cada arquivo ficam só as
 * {@value #VERSOES_GUARDADAS} versões mais recentes no diretório bruto.
 */
@Component
@EnableConfigurationProperties(FileProperties.class)
public class ChamberFilesClient {

    static final int ATTEMPTS = 20;
    static final int RETAINED_VERSIONS = 2;
    private static final Logger log = LoggerFactory.getLogger(ChamberFilesClient.class);

    private final FileProperties properties;
    private final HttpClient http;
    private final Set<String> allowedHosts;

    public ChamberFilesClient(FileProperties properties) {
        this.properties = properties;
        this.allowedHosts = Set.copyOf(List.of(host(properties.urlBase()), host(properties.urlCota().replace("{ano}", "0"))));
        // HTTP/1.1: no HTTP/2 o servidor encerra downloads grandes com RST_STREAM, sem permitir retomada.
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /** URL completa de um arquivo a partir do caminho relativo (ex.: "votacoes/csv/votacoes-2024.csv"). */
    public String url(String relativePath) {
        return properties.urlBase().replaceAll("/+$", "") + "/" + relativePath;
    }

    /**
     * @param url   URL completa do arquivo.
     * @param folder Subpasta local (ex.: "votacoes").
     * @throws FileUnavailableException se o servidor responder 404 (ex.: ano ainda sem arquivo).
     */
    public DownloadedFile download(String url, String folder) {
        Path temporary = null;
        try {
            Path destinationFolder = Files.createDirectories(properties.diretorioBruto().resolve(folder));
            String nome = url.substring(url.lastIndexOf('/') + 1);
            temporary = Files.createTempFile(destinationFolder, nome + "-", ".part");
            downloadWithResume(url, temporary);

            byte[] hash = sha256(temporary);
            int point = nome.indexOf('.');
            String base = point > 0 ? nome.substring(0, point) : nome;
            String extension = point > 0 ? nome.substring(point) : "";
            Path destination = destinationFolder.resolve(base + "-" + HexFormat.of().formatHex(hash, 0, 6) + extension);
            Files.move(temporary, destination, StandardCopyOption.REPLACE_EXISTING);
            deleteOldVersions(destinationFolder, base, extension);
            return new DownloadedFile(url, destination, hash);
        } catch (IOException e) {
            delete(temporary);
            throw new UncheckedIOException("Falha ao baixar " + url, e);
        } catch (RuntimeException e) {
            delete(temporary);
            throw e;
        }
    }

    private void downloadWithResume(String url, Path arquivo) throws IOException {
        long receivedItems = 0;
        Long total = null;
        String etag = null;

        for (int attempt = 1; ; attempt++) {
            HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).timeout(properties.timeout()).GET();
            if (receivedItems > 0) {
                request.header("Range", "bytes=" + receivedItems + "-");
                if (etag != null) request.header("If-Range", etag);
            }
            HttpResponse<InputStream> response;
            try {
                response = send(request.build());
            } catch (IOException e) {
                if (attempt >= ATTEMPTS) throw e;
                log.info("Conexão com {} falhou ({}); nova tentativa", url, e.toString());
                continue;
            }
            int status = response.statusCode();
            if (!allowedHosts.contains(host(response.uri().toString()))) {
                response.body().close();
                throw new IOException("Download de " + url + " redirecionado para fora da Câmara: " + response.uri());
            }

            if (status == 404) {
                response.body().close();
                throw new FileUnavailableException(url, status);
            }
            if (status != 200 && status != 206) {
                response.body().close();
                throw new IOException("Download de " + url + " respondeu HTTP " + status);
            }
            if (status == 200) {
                // Primeira requisição, ou o arquivo mudou no servidor (If-Range): recomeça do zero.
                receivedItems = 0;
                total = response.headers().firstValueAsLong("Content-Length").stream().boxed().findFirst().orElse(null);
                etag = response.headers().firstValue("ETag").orElse(null);
            } else if (total == null) {
                total = contentRangeTotal(response).orElse(null);
            }
            long maximo = properties.maxSize().toBytes();
            if (total != null && total > maximo) {
                response.body().close();
                throw new IOException("Arquivo " + url + " tem " + total + " bytes, acima do máximo de " + maximo);
            }

            OpenOptions mode = status == 200 ? OpenOptions.SUBSTITUIR : OpenOptions.ACRESCENTAR;
            try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(arquivo, mode.options)) {
                copyUpTo(in, out, maximo - (status == 200 ? 0 : receivedItems), url);
            } catch (SizeExceededException e) {
                throw e;
            } catch (IOException e) {
                receivedItems = Files.size(arquivo);
                if (attempt >= ATTEMPTS) throw e;
                log.info("Download de {} interrompido em {} de {} bytes; retomando (tentativa {})",
                        url, receivedItems, total, attempt + 1);
                continue;
            }
            receivedItems = Files.size(arquivo);
            if (total == null || receivedItems >= total) return;
            if (attempt >= ATTEMPTS) throw new IOException("Download incompleto: " + receivedItems + " de " + total);
        }
    }

    /** Copia até {@code limite} bytes; um byte além disso interrompe o download (sem Content-Length confiável). */
    private static void copyUpTo(InputStream in, OutputStream out, long limite, String url) throws IOException {
        byte[] buffer = new byte[1 << 16];
        long copied = 0;
        for (int n; (n = in.read(buffer)) > 0; ) {
            copied += n;
            if (copied > limite) throw new SizeExceededException(url);
            out.write(buffer, 0, n);
        }
    }

    /**
     * Apaga as versões mais antigas do arquivo (mesmo nome, outro hash), mantendo as {@value #VERSOES_GUARDADAS}
     * mais recentes. Uma falha ao apagar não interrompe a carga.
     */
    private static void deleteOldVersions(Path folder, String base, String extension) {
        String pattern = Pattern.quote(base) + "-[0-9a-f]{12}" + Pattern.quote(extension);
        try (Stream<Path> arquivos = Files.list(folder)) {
            List<Path> versions = arquivos.filter(a -> a.getFileName().toString().matches(pattern))
                    .sorted(Comparator.comparing(ChamberFilesClient::modifiedAt).reversed())
                    .toList();
            versions.stream().skip(RETAINED_VERSIONS).forEach(ChamberFilesClient::delete);
        } catch (IOException | UncheckedIOException e) {
            log.warn("Não foi possível apagar versões antigas de {} em {}: {}", base, folder, e.toString());
        }
    }

    private static FileTime modifiedAt(Path arquivo) {
        try {
            return Files.getLastModifiedTime(arquivo);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String host(String url) {
        String host = URI.create(url).getHost();
        return host == null ? "" : host.toLowerCase(Locale.ROOT);
    }

    private HttpResponse<InputStream> send(HttpRequest request) throws IOException {
        try {
            return http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Download interrompido: " + request.uri(), e);
        }
    }

    /** "bytes 50000000-98473105/98473106" → 98473106. */
    private static Optional<Long> contentRangeTotal(HttpResponse<?> response) {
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

    private static void delete(Path arquivo) {
        if (arquivo == null) return;
        try {
            Files.deleteIfExists(arquivo);
        } catch (IOException ignored) {
            // arquivo parcial em pasta temporária
        }
    }

    private enum OpenOptions {
        SUBSTITUIR(StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE),
        ACRESCENTAR(StandardOpenOption.CREATE, StandardOpenOption.APPEND);

        final StandardOpenOption[] options;

        OpenOptions(StandardOpenOption... options) {
            this.options = options;
        }
    }

    /** O arquivo passou do tamanho máximo durante a cópia; não é retomado. */
    static class SizeExceededException extends IOException {
        SizeExceededException(String url) {
            super("Arquivo " + url + " passou do tamanho máximo configurado (nexopublico.arquivos.tamanho-maximo)");
        }
    }

    /** O arquivo não existe (ex.: ano ainda sem dados). */
    public static class FileUnavailableException extends RuntimeException {
        private final int status;

        public FileUnavailableException(String url, int status) {
            super("Download de " + url + " respondeu HTTP " + status);
            this.status = status;
        }

        public int status() { return status; }
    }
}
