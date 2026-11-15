package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ExportField;
import br.dev.gfmachado.nexopublico.core.model.ExportDataset;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenceQueries;

import java.io.OutputStream;
import java.util.List;

/** Leitura dos conjuntos da base para download a partir do banco. */
public interface DatasetExportPort {

    /** Anos com dados do conjunto, em ordem crescente. */
    List<Integer> anos(ExportDataset conjunto);

    /** Escreve o CSV (cabeçalho e linhas, UTF-8) do conjunto no ano; devolve o número de linhas de dados. */
    long escrever(ExportDataset conjunto, int ano, OutputStream saida);

    /** Cargas concluídas mais recentes dos recursos de origem do conjunto, no ano (e os cadastros). */
    List<Integer> cargas(ExportDataset conjunto, int ano);

    /** DataFile da Câmara, data e SHA-256 de cada carga (para as fontes do pacote de dados). */
    List<ReferenceQueries.LatestDataLoad> origens(List<Integer> cargas);

    /** Título, descrição e colunas do conjunto (dicionário de dados). */
    Dictionary dicionario(ExportDataset conjunto);

    record Dictionary(String titulo, String descricao, List<String> observacoes, List<ExportField> campos) {}
}
