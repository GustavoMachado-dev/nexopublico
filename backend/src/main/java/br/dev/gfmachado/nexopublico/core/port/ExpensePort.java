package br.dev.gfmachado.nexopublico.core.port;

import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.core.model.Page;

import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

/**
 * Port to the allowance (CEAP) expenses: paginated lists, totals by category and month, the year replacement of
 * a data load and the values per category used by the outlier analyses.
 */
public interface ExpensePort {

    /**
     * A deputy's expense entries, filtered and paginated, most recent first by accrual period (allowance
     * month); the invoice may have been issued in another month.
     */
    Page<Expense> list(ExpenseCriteria criterion);

    /** Total per category for a deputy in the year (and month, if given). */
    List<CategorySpending> totalsByCategory(int deputyId, int year, Integer month);

    /** Net spending (cents) per month of the year, January to December (12 values; 0 in months with no spending). */
    List<Long> totalsByMonth(int deputyId, int year);

    /**
     * Replaces all expense entries of the year with the given ones, in one transaction. Creates deputies,
     * categories and suppliers that do not exist yet and resolves the party acronym.
     * Entries are consumed as a stream, without loading the whole year into memory.
     *
     * @param beforeConfirming Receives the persisted count before the commit; if it throws, the transaction is
     *                         rolled back and the year stays as it was.
     * @return number of expense entries persisted.
     */
    int replaceYear(int year, Stream<AllowanceEntry> entries, int loadId, IntConsumer beforeConfirming);

    /** Net amounts of the year grouped by category (id → amounts in cents). */
    Map<Integer, long[]> valuesByCategory(int year);
}
