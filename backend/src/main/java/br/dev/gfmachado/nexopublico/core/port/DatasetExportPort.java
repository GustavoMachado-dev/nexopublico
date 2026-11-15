package br.dev.gfmachado.nexopublico.core.port;

import com.fasterxml.jackson.annotation.JsonProperty;

import br.dev.gfmachado.nexopublico.core.model.ExportField;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.query.ReferenceQueries;

import java.io.OutputStream;
import java.util.List;

/** Leitura dos conjuntos da base para download a partir do banco. */
public interface DatasetExportPort {

    /** Anos com dados do conjunto, em ordem crescente. */
    List<Integer> years(ExportDataset dataset);

    /** Escreve o CSV (cabeçalho e linhas, UTF-8) do conjunto no ano; devolve o número de linhas de dados. */
    long write(ExportDataset dataset, int year, OutputStream output);

    /** Cargas concluídas mais recentes dos recursos de origem do conjunto, no ano (e os cadastros). */
    List<Integer> loads(ExportDataset dataset, int year);

    /** DataFile da Câmara, data e SHA-256 de cada carga (para as fontes do pacote de dados). */
    List<ReferenceQueries.LatestDataLoad> origins(List<Integer> loads);

    /** Título, descrição e colunas do conjunto (dicionário de dados). */
    Dictionary dictionary(ExportDataset dataset);

    record Dictionary(@JsonProperty("titulo") String title, @JsonProperty("descricao") String description, @JsonProperty("observacoes") List<String> notes, @JsonProperty("campos") List<ExportField> fields) {}
}
