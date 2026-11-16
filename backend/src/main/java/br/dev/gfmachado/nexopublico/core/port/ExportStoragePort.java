package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ExportDataset;

import java.io.OutputStream;
import java.nio.file.Path;

/** Downloadable dataset files, outside the database. Publishing is atomic: a half-written file is never served. */
public interface ExportStoragePort {

    /** Temporary file to write to; it only becomes visible after {@link #publish}. */
    Writing created(ExportDataset dataset, int year);

    /** Makes the written file visible under a name that includes the start of the hash; returns the name. */
    String publish(Writing writing, String sha256);

    /** Discards the temporary file (write failure). */
    void discard(Writing writing);

    /** Path of a published file. */
    Path path(String file);

    /** Whether the published file is on disk (the record may outlive a lost or wiped volume). */
    boolean exists(String file);

    /** Deletes the previous versions of the dataset and year, keeping {@code current}. */
    void deletePrevious(ExportDataset dataset, int year, String current);

    interface Writing {
        OutputStream output();
    }
}
