package br.dev.gfmachado.nexopublico.core.port;

import com.fasterxml.jackson.annotation.JsonProperty;

import br.dev.gfmachado.nexopublico.core.model.ExportField;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;

import java.io.OutputStream;
import java.util.List;

/** Reads the downloadable datasets from the database. */
public interface DatasetExportPort {

    /** Years with data for the dataset, in ascending order. */
    List<Integer> years(ExportDataset dataset);

    /** Writes the dataset's CSV (header and rows, UTF-8) for the year; returns the number of data rows. */
    long write(ExportDataset dataset, int year, OutputStream output);

    /** Most recent completed data loads of the dataset's source resources in the year (plus reference data). */
    List<Integer> loads(ExportDataset dataset, int year);

    /** Chamber data file, date and SHA-256 of each data load (for the data package sources). */
    List<ReferenceQueries.LatestDataLoad> origins(List<Integer> loads);

    /** Title, description and columns of the dataset (data dictionary). */
    Dictionary dictionary(ExportDataset dataset);

    record Dictionary(@JsonProperty("titulo") String title, @JsonProperty("descricao") String description, @JsonProperty("observacoes") List<String> notes, @JsonProperty("campos") List<ExportField> fields) {}
}
