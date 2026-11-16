package br.dev.gfmachado.nexopublico.core.model;

import java.util.List;

/**
 * @param rowsRead    Data rows in the file (excluding the header).
 * @param rowsWritten Rows inserted or updated in the resource's main table.
 * @param columns        Header received, in file order.
 * @param warning          Header difference that did not prevent the data load (e.g. new columns), or null.
 */
public record ImportResult(int rowsRead, int rowsWritten, List<String> columns, String warning) {}
