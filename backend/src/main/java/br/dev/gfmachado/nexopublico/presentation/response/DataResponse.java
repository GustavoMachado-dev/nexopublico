package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.OffsetDateTime;
import java.util.List;

/** Base para download: catálogo de conjuntos e arquivos. */
public final class DataResponse {

    private DataResponse() {}

    public record Catalog(License licenca, String fonte, List<Dataset> conjuntos) {}

    public record License(String nome, String url) {}

    /**
     * @param dicionario Endereço do pacote de dados (datapackage.json) do conjunto.
     * @param arquivos   Um por ano; vazio enquanto nenhuma carga gerou o conjunto.
     */
    public record Dataset(String conjunto, String titulo, String descricao, List<String> observacoes, List<Field> campos,
                           String dicionario, List<DataFile> arquivos) {}

    /** @param tipo Kind do Table Schema: integer, number, string, date, datetime ou boolean. */
    public record Field(String nome, String tipo, String descricao) {}

    /**
     * @param url    Endereço do arquivo, relativo à API.
     * @param linhas Linhas de dados, sem o cabeçalho.
     * @param bytes  Tamanho comprimido.
     * @param sha256 SHA-256 do arquivo comprimido.
     */
    public record DataFile(int ano, String url, long linhas, long bytes, String sha256, OffsetDateTime geradaEm,
                          List<Origin> origens) {}

    /** DataLoad da Câmara de que os dados vieram: arquivo (ou API), data e SHA-256 do arquivo. */
    public record Origin(int cargaId, String recurso, Integer ano, String origem, String sha256, OffsetDateTime concluidaEm) {}
}
