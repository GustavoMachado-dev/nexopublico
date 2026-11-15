package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;
import java.util.List;

/** Base para download: catálogo de conjuntos e arquivos. */
public final class DataResponse {

    private DataResponse() {}

    public record Catalog(@JsonProperty("licenca") License license, @JsonProperty("fonte") String source, @JsonProperty("conjuntos") List<Dataset> datasets) {}

    public record License(@JsonProperty("nome") String name, String url) {}

    /**
     * @param dictionary Endereço do pacote de dados (datapackage.json) do conjunto.
     * @param files   Um por ano; vazio enquanto nenhuma carga gerou o conjunto.
     */
    public record Dataset(@JsonProperty("conjunto") String dataset, @JsonProperty("titulo") String title, @JsonProperty("descricao") String description, @JsonProperty("observacoes") List<String> notes, @JsonProperty("campos") List<Field> fields,
                           @JsonProperty("dicionario") String dictionary, @JsonProperty("arquivos") List<DataFile> files) {}

    /** @param kind Kind do Table Schema: integer, number, string, date, datetime ou boolean. */
    public record Field(@JsonProperty("nome") String name, @JsonProperty("tipo") String kind, @JsonProperty("descricao") String description) {}

    /**
     * @param url    Endereço do arquivo, relativo à API.
     * @param rows Linhas de dados, sem o cabeçalho.
     * @param bytes  Tamanho comprimido.
     * @param sha256 SHA-256 do arquivo comprimido.
     */
    public record DataFile(@JsonProperty("ano") int year, String url, @JsonProperty("linhas") long rows, long bytes, String sha256, @JsonProperty("geradaEm") OffsetDateTime generatedAt,
                          @JsonProperty("origens") List<Origin> origins) {}

    /** DataLoad da Câmara de que os dados vieram: arquivo (ou API), data e SHA-256 do arquivo. */
    public record Origin(@JsonProperty("cargaId") int loadId, @JsonProperty("recurso") String resource, @JsonProperty("ano") Integer year, @JsonProperty("origem") String origin, String sha256, @JsonProperty("concluidaEm") OffsetDateTime completedAt) {}
}
