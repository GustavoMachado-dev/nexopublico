package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ResultadoImportacao;
import br.dev.gfmachado.nexopublico.core.rule.ValidacaoCarga;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;

/**
 * Importação ELT de um arquivo em massa: o CSV é carregado como texto numa área temporária e a conversão
 * para as tabelas do domínio é feita em conjunto, pelo script do recurso. Tudo numa transação.
 */
public interface ImportacaoArquivoPorta {

    /**
     * @param recurso    Nome do script de importação (ex.: "votacoes").
     * @param csv        Conteúdo do CSV (UTF-8, separador ';', com cabeçalho). Não é fechado aqui.
     * @param parametros Parâmetros do script além de "carga" (ex.: "ano", "legislatura").
     * @param anterior   Última carga concluída do mesmo arquivo, base da validação ({@link ValidacaoCarga}).
     * @throws br.dev.gfmachado.nexopublico.core.exception.CargaRecusadaException se o arquivo não passar na
     *         validação; nada do arquivo fica gravado.
     */
    ResultadoImportacao importar(String recurso, InputStream csv, Map<String, Object> parametros, int cargaId,
                                 Optional<ValidacaoCarga.Anterior> anterior);
}
