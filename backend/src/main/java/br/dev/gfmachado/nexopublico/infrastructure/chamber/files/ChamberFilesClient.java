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
 * Downloads the Chamber's bulk files (https://dadosabertos.camara.leg.br/arquivos) to
 * {@code diretorioBruto/<folder>/}, with the hash in the name. The current year's files are regenerated
 * daily by the Chamber.
 *
 * The Chamber's server closes long connections (~18 s or ~46 MB), so large files never arrive
 * in a single request. The download resumes where it stopped using HTTP Range, up to {@value #ATTEMPTS}
 * times; If-Range with the ETag ensures that, if the file changes midway, it starts over from scratch.
 *
 * Safeguards: a file larger than {@code maxSize} is rejected (by Content-Length or during the copy); a
 * redirect outside the configured hosts is rejected; only the {@value #RETAINED_VERSIONS} most recent
 * versions of each file are kept in the raw directory.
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
        // HTTP/1.1: over HTTP/2 the server ends large downloads with RST_STREAM, without allowing a resume.
        this.http = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(10))
                .build();
    }

    /** Full URL of a file from its relative path (e.g. "votacoes/csv/votacoes-2024.csv"). */
    public String url(String relativePath) {
        return properties.urlBase().replaceAll("/+$", "") + "/" + relativePath;
    }

    /**
     * @param url    Full URL of the file.
     * @param folder Local subfolder (e.g. "votacoes").
     * @throws FileUnavailableException if the server responds 404 (e.g. a year with no file yet).
     */
    public DownloadedFile download(String url, String folder) {
        Path temporary = null;
        try {
            Path destinationFolder = Files.createDirectories(properties.rawDirectory().resolve(folder));
            String name = url.substring(url.lastIndexOf('/') + 1);
            temporary = Files.createTempFile(destinationFolder, name + "-", ".part");
            downloadWithResume(url, temporary);

            byte[] hash = sha256(temporary);
            int point = name.indexOf('.');
            String base = point > 0 ? name.substring(0, point) : name;
            String extension = point > 0 ? name.substring(point) : "";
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

    private void downloadWithResume(String url, Path file) throws IOException {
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
                log.info("Connection to {} failed ({}); retrying", url, e.toString());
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
                // First request, or the file changed on the server (If-Range): start over from scratch.
                receivedItems = 0;
                total = response.headers().firstValueAsLong("Content-Length").stream().boxed().findFirst().orElse(null);
                etag = response.headers().firstValue("ETag").orElse(null);
            } else if (total == null) {
                total = contentRangeTotal(response).orElse(null);
            }
            long max = properties.maxSize().toBytes();
            if (total != null && total > max) {
                response.body().close();
                throw new IOException("Arquivo " + url + " tem " + total + " bytes, acima do máximo de " + max);
            }

            OpenOptions mode = status == 200 ? OpenOptions.SUBSTITUIR : OpenOptions.ACRESCENTAR;
            try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(file, mode.options)) {
                copyUpTo(in, out, max - (status == 200 ? 0 : receivedItems), url);
            } catch (SizeExceededException e) {
                throw e;
            } catch (IOException e) {
                receivedItems = Files.size(file);
                if (attempt >= ATTEMPTS) throw e;
                log.info("Download of {} interrupted at {} of {} bytes; resuming (attempt {})",
                        url, receivedItems, total, attempt + 1);
                continue;
            }
            receivedItems = Files.size(file);
            if (total == null || receivedItems >= total) return;
            if (attempt >= ATTEMPTS) throw new IOException("Download incompleto: " + receivedItems + " de " + total);
        }
    }

    /** Copies up to {@code limit} bytes; one byte beyond that aborts the download (no reliable Content-Length). */
    private static void copyUpTo(InputStream in, OutputStream out, long limit, String url) throws IOException {
        byte[] buffer = new byte[1 << 16];
        long copied = 0;
        for (int n; (n = in.read(buffer)) > 0; ) {
            copied += n;
            if (copied > limit) throw new SizeExceededException(url);
            out.write(buffer, 0, n);
        }
    }

    /**
     * Deletes the older versions of the file (same name, different hash), keeping the {@value #RETAINED_VERSIONS}
     * most recent ones. A failure to delete does not interrupt the data load.
     */
    private static void deleteOldVersions(Path folder, String base, String extension) {
        String pattern = Pattern.quote(base) + "-[0-9a-f]{12}" + Pattern.quote(extension);
        try (Stream<Path> files = Files.list(folder)) {
            List<Path> versions = files.filter(a -> a.getFileName().toString().matches(pattern))
                    .sorted(Comparator.comparing(ChamberFilesClient::modifiedAt).reversed())
                    .toList();
            versions.stream().skip(RETAINED_VERSIONS).forEach(ChamberFilesClient::delete);
        } catch (IOException | UncheckedIOException e) {
            log.warn("Could not delete old versions of {} in {}: {}", base, folder, e.toString());
        }
    }

    private static FileTime modifiedAt(Path file) {
        try {
            return Files.getLastModifiedTime(file);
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

    private static byte[] sha256(Path file) throws IOException {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            try (InputStream in = Files.newInputStream(file)) {
                byte[] buffer = new byte[1 << 16];
                for (int n; (n = in.read(buffer)) > 0; ) sha.update(buffer, 0, n);
            }
            return sha.digest();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void delete(Path file) {
        if (file == null) return;
        try {
            Files.deleteIfExists(file);
        } catch (IOException ignored) {
            // partial file in a temporary folder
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

    /** The file exceeded the maximum size during the copy; it is not resumed. */
    static class SizeExceededException extends IOException {
        SizeExceededException(String url) {
            super("Arquivo " + url + " passou do tamanho máximo configurado (nexopublico.arquivos.tamanho-maximo)");
        }
    }

    /** The file does not exist (e.g. a year with no data yet). */
    public static class FileUnavailableException extends RuntimeException {
        private final int status;

        public FileUnavailableException(String url, int status) {
            super("Download de " + url + " respondeu HTTP " + status);
            this.status = status;
        }

        public int status() { return status; }
    }
}
