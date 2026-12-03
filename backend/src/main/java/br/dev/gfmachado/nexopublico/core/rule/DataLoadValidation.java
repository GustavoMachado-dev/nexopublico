package br.dev.gfmachado.nexopublico.core.rule;

import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException;
import br.dev.gfmachado.nexopublico.core.exception.DataLoadRejectedException.Reason;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Validation of a Chamber file before the data load takes effect.
 *
 * Format: every column the load scripts use must be in the header. Extra columns do not block the load, but
 * produce a warning (the Chamber may be changing the file).
 *
 * Sanity, compared with the last completed data load of the same file and the same script version:
 *   - file with no rows;
 *   - fewer than half the rows of the previous load (truncated or replaced file);
 *   - yield (written ÷ read) below half the previous one: values in a format the conversion does not
 *     recognize are silently dropped by the scripts' filters, and the load would wipe good data.
 * Below {@link #MIN_TO_COMPARE} rows, the comparison is unreliable and only an empty file is rejected.
 */
public final class DataLoadValidation {

    static final double MAX_DROP = 0.5;
    static final int MIN_TO_COMPARE = 100;

    /** Counts from the last completed data load of the same file. */
    public record Previous(int rowsRead, int rowsWritten, boolean sameVersion, List<String> columns) {}

    private DataLoadValidation() {}

    /** Rejects if a required column is missing; returns a warning about column changes since the last load, if any. */
    public static Optional<String> verifyFormat(Collection<String> required, List<String> received,
                                                    Optional<Previous> previous) {
        /** Required columns missing from the header: the load is rejected. */
        Set<String> missing = new TreeSet<>(required);

        received.forEach(missing::remove);

        if (!missing.isEmpty()) {
            throw new DataLoadRejectedException(Reason.FORMAT,
                    "Colunas ausentes no arquivo: " + String.join(", ", missing) + ". Recebidas: "
                            + String.join(", ", received));
        }

        if (previous.isEmpty() || previous.get().columns() == null) return Optional.empty();

        /** Columns that are new since the last load. */
        Set<String> newItems = new TreeSet<>(received);

        previous.get().columns().forEach(newItems::remove);

        /** Columns that stopped coming (none of them is used, or the load would have been rejected above). */
        Set<String> removed = new TreeSet<>(previous.get().columns());

        received.forEach(removed::remove);

        if (newItems.isEmpty() && removed.isEmpty()) return Optional.empty();

        /** Warning describing the header change. */
        StringBuilder warning = new StringBuilder("Cabeçalho diferente da carga anterior.");

        if (!newItems.isEmpty()) warning.append(" Colunas novas: ").append(String.join(", ", newItems)).append('.');

        if (!removed.isEmpty()) warning.append(" Colunas que deixaram de vir (não usadas): ").append(String.join(", ", removed)).append('.');

        return Optional.of(warning.toString());
    }

    /** Rejects the load when the file looks empty, truncated or in a format the scripts drop. */
    public static void checkSanity(int readRows, int writtenRows, Optional<Previous> previous) {
        if (readRows == 0) throw new DataLoadRejectedException(Reason.SANITY, "O arquivo não tem linhas de dados.");

        /** Without a previous load large enough to compare, only a load that wrote nothing is rejected. */
        if (previous.isEmpty() || previous.get().rowsRead() < MIN_TO_COMPARE) {
            if (writtenRows == 0 && readRows >= MIN_TO_COMPARE) {
                throw new DataLoadRejectedException(Reason.SANITY,
                        "Nenhuma das " + readRows + " linhas lidas foi gravada.");
            }
            return;
        }

        Previous a = previous.get();

        /** Fewer than half the rows of the previous load: truncated or replaced file. */
        if (readRows < a.rowsRead() * MAX_DROP) {
            throw new DataLoadRejectedException(Reason.SANITY, String.format(Locale.ROOT,
                    "O arquivo tem %d linhas, menos da metade das %d da carga anterior.", readRows, a.rowsRead()));
        }
        if (!a.sameVersion() || a.rowsWritten() == 0) return;

        /** Yield (written ÷ read) below half the previous one, with the same script version. */
        double current = (double) writtenRows / readRows;

        double before = (double) a.rowsWritten() / a.rowsRead();

        if (current < before * MAX_DROP) {
            throw new DataLoadRejectedException(Reason.SANITY, String.format(Locale.ROOT,
                    "Só %.1f%% das linhas foram gravadas (%d de %d); na carga anterior, %.1f%%. Algum valor do "
                            + "arquivo pode ter mudado de formato.", current * 100, writtenRows, readRows, before * 100));
        }
    }
}
