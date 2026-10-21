package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.CampoExportacao;
import br.dev.gfmachado.nexopublico.core.model.ConjuntoExportacao;
import br.dev.gfmachado.nexopublico.core.model.consulta.ReferenciasConsulta;

import java.io.OutputStream;
import java.util.List;

/** Leitura dos conjuntos da base para download a partir do banco. */
public interface ExportacaoPorta {

    /** Anos com dados do conjunto, em ordem crescente. */
    List<Integer> anos(ConjuntoExportacao conjunto);

    /** Escreve o CSV (cabeçalho e linhas, UTF-8) do conjunto no ano; devolve o número de linhas de dados. */
    long escrever(ConjuntoExportacao conjunto, int ano, OutputStream saida);

    /** Cargas concluídas mais recentes dos recursos de origem do conjunto, no ano (e os cadastros). */
    List<Integer> cargas(ConjuntoExportacao conjunto, int ano);

    /** Arquivo da Câmara, data e SHA-256 de cada carga (para as fontes do pacote de dados). */
    List<ReferenciasConsulta.UltimaCarga> origens(List<Integer> cargas);

    /** Título, descrição e colunas do conjunto (dicionário de dados). */
    Dicionario dicionario(ConjuntoExportacao conjunto);

    record Dicionario(String titulo, String descricao, List<String> observacoes, List<CampoExportacao> campos) {}
}
