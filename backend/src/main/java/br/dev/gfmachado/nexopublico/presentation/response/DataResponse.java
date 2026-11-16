package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;

/** Downloadable dataset: catalog of datasets and files. */
public final class DataResponse {

    private DataResponse() {}

    public record Catalog(@JsonProperty("licenca") License license, @JsonProperty("fonte") String source, @JsonProperty("conjuntos") List<Dataset> datasets) {}

    public record License(@JsonProperty("nome") String name, String url) {}

    /**
     * @param dictionary Address of the dataset's data package (datapackage.json).
     * @param files      One per year; empty while no data load has generated the dataset.
     */
    public record Dataset(@JsonProperty("conjunto") String dataset, @JsonProperty("titulo") String title, @JsonProperty("descricao") String description, @JsonProperty("observacoes") List<String> notes, @JsonProperty("campos") List<Field> fields,
                           @JsonProperty("dicionario") String dictionary, @JsonProperty("arquivos") List<DataFile> files) {}

    /** @param kind Table Schema type: integer, number, string, date, datetime or boolean. */
    public record Field(@JsonProperty("nome") String name, @JsonProperty("tipo") String kind, @JsonProperty("descricao") String description) {}

    /**
     * @param url    File address, relative to the API.
     * @param rows   Data rows, without the header.
     * @param bytes  Compressed size.
     * @param sha256 SHA-256 of the compressed file.
     */
    public record DataFile(@JsonProperty("ano") int year, String url, @JsonProperty("linhas") long rows, long bytes, String sha256, @JsonProperty("geradaEm") OffsetDateTime generatedAt,
                          @JsonProperty("origens") List<Origin> origins) {}

    /** Chamber data load the data came from: file (or API), date and SHA-256 of the file. */
    public record Origin(@JsonProperty("cargaId") int loadId, @JsonProperty("recurso") String resource, @JsonProperty("ano") Integer year, @JsonProperty("origem") String origin, String sha256, @JsonProperty("concluidaEm") OffsetDateTime completedAt) {}
}
