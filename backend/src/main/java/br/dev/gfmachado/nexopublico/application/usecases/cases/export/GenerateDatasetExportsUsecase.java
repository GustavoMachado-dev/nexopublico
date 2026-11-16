package br.dev.gfmachado.nexopublico.application.usecases.cases.export;

import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.DatasetExport;
import br.dev.gfmachado.nexopublico.core.port.ExportStoragePort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportPort;
import br.dev.gfmachado.nexopublico.core.port.DatasetExportRecordPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.zip.GZIPOutputStream;

/**
 * Generates a year's files of the downloadable database: for each requested dataset that has data in the year,
 * writes the gzip-compressed CSV to a temporary file, calculates the SHA-256 of the compressed file (what is
 * downloaded), publishes, records and deletes the previous version. A dataset that fails is logged and does not
 * stop the others; its previous version stays published.
 *
 * The JDK's gzip writes a zero timestamp in the header, so the same content produces the same hash.
 */
@Component
public class GenerateDatasetExportsUsecase implements Usecase<GenerateDatasetExportsUsecase.Input, List<DatasetExport>> {

    private static final Logger log = LoggerFactory.getLogger(GenerateDatasetExportsUsecase.class);
    private static final int BUFFER = 1 << 16;

    public record Input(int year, Set<ExportDataset> datasets) {}

    private final DatasetExportPort export;
    private final ExportStoragePort storage;
    private final DatasetExportRecordPort registryEntry;

    public GenerateDatasetExportsUsecase(DatasetExportPort export, ExportStoragePort storage,
                                   DatasetExportRecordPort registryEntry) {
        this.export = export;
        this.storage = storage;
        this.registryEntry = registryEntry;
    }

    @Override
    public List<DatasetExport> execute(Input input) {
        List<DatasetExport> generatedExports = new ArrayList<>();
        for (ExportDataset dataset : Arrays.stream(ExportDataset.values()).filter(input.datasets()::contains).toList()) {
            if (!export.years(dataset).contains(input.year())) continue;
            try {
                generatedExports.add(generate(dataset, input.year()));
            } catch (RuntimeException e) {
                log.error("Export of {} {} failed; the previous version stays published", dataset.code(), input.year(), e);
            }
        }
        return generatedExports;
    }

    private DatasetExport generate(ExportDataset dataset, int year) {
        long start = System.nanoTime();
        ExportStoragePort.Writing writing = storage.created(dataset, year);
        MessageDigest sha = sha256();
        long rows;
        try (OutputStream output = new GZIPOutputStream(
                new DigestOutputStream(new BufferedOutputStream(writing.output(), BUFFER), sha), BUFFER)) {
            rows = export.write(dataset, year, output);
        } catch (IOException | RuntimeException e) {
            storage.discard(writing);
            if (e instanceof RuntimeException r) throw r;
            throw new UncheckedIOException((IOException) e);
        }
        String hash = HexFormat.of().formatHex(sha.digest());
        String file = storage.publish(writing, hash);
        long bytes;
        try {
            bytes = Files.size(storage.path(file));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        DatasetExport generated = new DatasetExport(dataset, year, file, rows, bytes, hash, export.loads(dataset, year),
                OffsetDateTime.now());
        registryEntry.register(generated);
        storage.deletePrevious(dataset, year, file);
        log.info("Export {} {}: {} rows, {} bytes in {} ms", dataset.code(), year, rows, bytes,
                (System.nanoTime() - start) / 1_000_000);
        return generated;
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
