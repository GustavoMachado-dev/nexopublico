package br.dev.gfmachado.nexopublico.application.usecases.cases.synchronization;

import br.dev.gfmachado.nexopublico.application.dto.DataLoadResultDTO;
import br.dev.gfmachado.nexopublico.application.usecases.contracts.Usecase;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.model.NewDataLoad;
import br.dev.gfmachado.nexopublico.core.model.ImportResult;
import br.dev.gfmachado.nexopublico.core.port.DataLoadPort;
import br.dev.gfmachado.nexopublico.core.port.FileImportPort;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.DownloadedFile;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.ChamberFilesClient;
import br.dev.gfmachado.nexopublico.infrastructure.chamber.files.ChamberFilesClient.FileUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Loads a bulk file (ELT):
 *   1. downloads and calculates the SHA-256; if the file matches the last completed load's, stops (NO_CHANGES)
 *   2. opens the data load in {@code controle.carga}
 *   3. imports: COPY into the staging area + the resource's SQL script, in one transaction, with format
 *      and sanity validation against the last completed load of the same file
 *   4. completes the data load (or records the rejection or the failure)
 */
@Component
public class LoadFileUsecase implements Usecase<LoadFileUsecase.Input, DataLoadResultDTO> {

    /**
     * Carries the file to load and its reference.
     *
     * @param reference year (Scope.YEAR), legislative term (Scope.TERM) or null (Scope.SINGLE)
     * @param force reloads even if the file has not changed (e.g. after changing a script)
     */
    public record Input(
        ChamberFile file,
        Integer reference,
        boolean force
    ) {}

    private static final Logger log = LoggerFactory.getLogger(LoadFileUsecase.class);

    private final ChamberFilesClient files;
    private final DataLoadPort loads;
    private final FileImportPort fileImport;

    /** Receives the Chamber's file portal, the data loads and the file import. */
    public LoadFileUsecase(ChamberFilesClient files, DataLoadPort loads, FileImportPort fileImport) {
        this.files = files;
        this.loads = loads;
        this.fileImport = fileImport;
    }

    /**
     * Runs the steps above for one file. An unavailable or unchanged file returns without opening a
     * data load; a rejected file returns REJECTED, and any other failure marks the data load as
     * failed and is thrown.
     */
    @Override
    public DataLoadResultDTO execute(Input input) {
        Instant start = Instant.now();
        ChamberFile file = input.file();
        Integer ref = input.reference();
        String url = files.url(file.path(ref));

        // 1. download + hash
        DownloadedFile downloaded;

        try {
            downloaded = files.download(url, file.resource());
        } catch (FileUnavailableException e) {
            log.warn(
                "{} ({}): file unavailable ({})",
                file.resource(),
                ref,
                e.getMessage()
            );

            return DataLoadResultDTO.unavailable(
                file.resource(),
                ref,
                Duration.between(start, Instant.now())
            );
        }

        Optional<DataLoadPort.LatestDataLoad> previous = loads.lastCompleted(file.resource(), url);

        if (!input.force()
            && previous.isPresent()
            && Arrays.equals(previous.get().hash(), downloaded.sha256())) {
            log.info(
                "{} ({}): file identical to the last data load",
                file.resource(),
                ref
            );

            return DataLoadResultDTO.unchanged(
                file.resource(),
                ref,
                Duration.between(start, Instant.now())
            );
        }

        // 2. opens the data load
        int loadId = loads.start(
            new NewDataLoad(
                NewDataLoad.LoadSource.ANNUAL_FILE,
                file.resource(),
                url,
                ChamberFile.SCRIPTS_VERSION,
                file.scope() == ChamberFile.Scope.YEAR ? LocalDate.of(ref, 1, 1) : null,
                file.scope() == ChamberFile.Scope.YEAR ? LocalDate.of(ref, 12, 31) : null,
                downloaded.sha256(),
                downloaded.path().toString()
            )
        );

        // 3. import
        try (InputStream csv = Files.newInputStream(downloaded.path())) {
            Map<String, Object> parameters = new HashMap<>();
            parameters.put("ano", file.scope() == ChamberFile.Scope.YEAR ? ref : null);
            parameters.put("legislatura", file.scope() == ChamberFile.Scope.TERM ? ref : null);

            ImportResult r = fileImport.importFile(
                file.resource(),
                csv,
                parameters,
                loadId,
                previous.flatMap(a -> a.forValidation(ChamberFile.SCRIPTS_VERSION))
            );

            // 4. completes
            loads.complete(
                loadId,
                r.rowsRead(),
                r.rowsWritten(),
                r.columns(),
                r.warning()
            );

            if (r.warning() != null) {
                log.warn(
                    "{} ({}): {}",
                    file.resource(),
                    ref,
                    r.warning()
                );
            }

            Duration duration = Duration.between(start, Instant.now());

            log.info(
                "{} ({}): {} read, {} written in {}",
                file.resource(),
                ref,
                r.rowsRead(),
                r.rowsWritten(),
                duration
            );

            return DataLoadResultDTO.completed(
                loadId,
                file.resource(),
                ref,
                r.rowsRead(),
                r.rowsWritten(),
                0,
                duration
            );
        } catch (DataLoadRejectedException e) {
            loads.reject(
                loadId,
                e.reason(),
                e.getMessage()
            );

            log.warn(
                "{} ({}): data load rejected ({}): {}",
                file.resource(),
                ref,
                e.reason(),
                e.getMessage()
            );

            return DataLoadResultDTO.rejected(
                loadId,
                file.resource(),
                ref,
                Duration.between(start, Instant.now()),
                e
            );
        } catch (IOException e) {
            loads.markFailed(loadId, e.toString());
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            loads.markFailed(loadId, rootCause(e));
            throw e;
        }
    }

    /** The exception and, when it has a cause, its innermost cause, for the data load's error. */
    private static String rootCause(Throwable e) {
        Throwable c = e;

        while (c.getCause() != null && c.getCause() != c) {
            c = c.getCause();
        }

        return e == c ? e.toString() : e + " | causa: " + c;
    }
}
