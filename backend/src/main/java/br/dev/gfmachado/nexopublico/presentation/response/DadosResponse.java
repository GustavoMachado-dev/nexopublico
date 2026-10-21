package br.dev.gfmachado.nexopublico.presentation.response;

import java.time.OffsetDateTime;
import java.util.List;

/** Base para download: catálogo de conjuntos e arquivos. */
public final class DadosResponse {

    private DadosResponse() {}

    public record Catalogo(Licenca licenca, String fonte, List<Conjunto> conjuntos) {}

    public record Licenca(String nome, String url) {}

    /**
     * @param dicionario Endereço do pacote de dados (datapackage.json) do conjunto.
     * @param arquivos   Um por ano; vazio enquanto nenhuma carga gerou o conjunto.
     */
    public record Conjunto(String conjunto, String titulo, String descricao, List<String> observacoes, List<Campo> campos,
                           String dicionario, List<Arquivo> arquivos) {}

    /** @param tipo Tipo do Table Schema: integer, number, string, date, datetime ou boolean. */
    public record Campo(String nome, String tipo, String descricao) {}

    /**
     * @param url    Endereço do arquivo, relativo à API.
     * @param linhas Linhas de dados, sem o cabeçalho.
     * @param bytes  Tamanho comprimido.
     * @param sha256 SHA-256 do arquivo comprimido.
     */
    public record Arquivo(int ano, String url, long linhas, long bytes, String sha256, OffsetDateTime geradaEm,
                          List<Origem> origens) {}

    /** Carga da Câmara de que os dados vieram: arquivo (ou API), data e SHA-256 do arquivo. */
    public record Origem(int cargaId, String recurso, Integer ano, String origem, String sha256, OffsetDateTime concluidaEm) {}
}
