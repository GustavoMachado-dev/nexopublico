package br.dev.gfmachado.nexopublico.application.usecases.cases.analyses;

import br.dev.gfmachado.nexopublico.application.service.HeavyQueries;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Net amounts of all the year's entries, by category: the expensive read of the outlier lab.
 * Cached per year, so that each combination of criterion and category does not read the whole
 * year from the database again.
 *
 * Only the lab uses this cache. The expense data load reads directly from the port, so as not
 * to calculate the statistics with the amounts from before the load.
 */
@Component
public class ValuesByCategory {

    private final ExpensePort expenses;
    private final HeavyQueries heavy;

    /** Receives the expense store and the limit on concurrent heavy queries. */
    public ValuesByCategory(ExpensePort expenses, HeavyQueries heavy) {
        this.expenses = expenses;
        this.heavy = heavy;
    }

    /** Reads the year's net amounts in cents, by category id, inside a heavy query slot. */
    @Cacheable(value = "valores-categoria", sync = true)
    public Map<Integer, long[]> ofYear(int year) {
        return heavy.execute(() -> expenses.valuesByCategory(year));
    }
}
