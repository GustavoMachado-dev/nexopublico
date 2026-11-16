package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ImportResult;
import br.dev.gfmachado.nexopublico.core.rule.DataLoadValidation;

import java.io.InputStream;
import java.util.Map;
import java.util.Optional;

/**
 * ELT import of a bulk file: the CSV is loaded as text into a staging area and the conversion into the
 * domain tables is done set-based, by the resource's script. All in one transaction.
 */
public interface FileImportPort {

    /**
     * @param resource    Name of the import script (e.g. "votacoes").
     * @param csv        CSV content (UTF-8, ';' separator, with header). It is not closed here.
     * @param parameters Script parameters besides "carga" (e.g. "ano", "legislatura").
     * @param previous   Last completed data load of the same file, the validation baseline
     *                   ({@link DataLoadValidation}).
     * @throws br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException if the file fails
     *         validation; nothing from the file is persisted.
     */
    ImportResult importFile(String resource, InputStream csv, Map<String, Object> parameters, int loadId,
                                 Optional<DataLoadValidation.Previous> previous);
}
