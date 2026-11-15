package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ImportResult;
import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;

/**
 * Importação ELT de um arquivo em massa: o CSV é carregado como texto numa área temporária e a conversão
 * para as tabelas do domínio é feita em conjunto, pelo script do recurso. Tudo numa transação.
 */
public interface FileImportPort {

    /**
     * @param resource    Nome do script de importação (ex.: "votacoes").
     * @param csv        Conteúdo do CSV (UTF-8, separador ';', com cabeçalho). Não é fechado aqui.
     * @param parameters Parâmetros do script além de "carga" (ex.: "ano", "legislatura").
     * @param previous   Última carga concluída do mesmo arquivo, base da validação ({@link DataLoadValidation}).
     * @throws br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException se o arquivo não passar na
     *         validação; nada do arquivo fica gravado.
     */
    ImportResult importFile(String resource, InputStream csv, Map<String, Object> parameters, int loadId,
                                 Optional<DataLoadValidation.Previous> previous);
}
