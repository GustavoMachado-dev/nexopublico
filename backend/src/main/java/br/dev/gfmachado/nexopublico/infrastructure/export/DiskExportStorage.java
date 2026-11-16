package br.dev.gfmachado.nexopublico.infrastructure.export;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.port.ExportStoragePort;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Downloadable database files on disk. Each file is written to a temporary file and published with an atomic
 * rename, named {dataset}-{year}-{first 12 characters of the SHA-256}.csv.gz: a download in progress keeps reading
 * the previous version to the end, and the previous one is only deleted after the new one has been recorded.
 */
@Component
@EnableConfigurationProperties(DatasetExportProperties.class)
public class DiskExportStorage implements ExportStoragePort {

    private static final Pattern NAME = Pattern.compile("[a-z-]+-\\d{4}-[0-9a-f]{12}\\.csv\\.gz");

    private final Path directory;

    public DiskExportStorage(DatasetExportProperties props) {
        this.directory = props.directory().toAbsolutePath().normalize();
    }

    private record FileWriting(ExportDataset dataset, int year, Path temporary, OutputStream output)
            implements Writing {}

    @Override
    public Writing created(ExportDataset dataset, int year) {
        try {
            Files.createDirectories(directory);
            Path temporary = Files.createTempFile(directory, dataset.code() + "-" + year + "-", ".tmp");
            return new FileWriting(dataset, year, temporary, Files.newOutputStream(temporary));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String publish(Writing writing, String sha256) {
        FileWriting e = (FileWriting) writing;
        String name = e.dataset().code() + "-" + e.year() + "-" + sha256.substring(0, 12) + ".csv.gz";
        try {
            e.output().close();
            Files.move(e.temporary(), directory.resolve(name), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return name;
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public void discard(Writing writing) {
        FileWriting e = (FileWriting) writing;
        try {
            e.output().close();
        } catch (IOException ignored) {
            // the file is deleted next
        }
        try {
            Files.deleteIfExists(e.temporary());
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    @Override
    public Path path(String file) {
        if (!NAME.matcher(file).matches()) throw new IllegalArgumentException("Nome de arquivo inválido: " + file);
        return directory.resolve(file);
    }

    @Override
    public boolean exists(String file) {
        return NAME.matcher(file).matches() && Files.isRegularFile(directory.resolve(file));
    }

    @Override
    public void deletePrevious(ExportDataset dataset, int year, String current) {
        String prefix = dataset.code() + "-" + year + "-";
        try (Stream<Path> files = Files.list(directory)) {
            for (Path p : files.toList()) {
                String name = p.getFileName().toString();
                if (name.startsWith(prefix) && NAME.matcher(name).matches() && !name.equals(current)) Files.deleteIfExists(p);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
