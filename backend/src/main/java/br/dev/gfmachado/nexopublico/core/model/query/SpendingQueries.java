package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Query models for the spending overview and for suppliers. Amounts in cents. */
public final class SpendingQueries {

    private SpendingQueries() {}

    /** @param party Party acronym on the expense date. */
    public record Filter(int year, Integer month, String party, String stateCode, Integer category) {}

    public record MonthValue(int month, long total) {}

    public record DeputySpending(int id, String name, String party, String stateCode, long total, int entries) {}

    public record PartySpending(String acronym, long total, int deputies) {}

    public record StateSpending(String stateCode, long total, int deputies) {}

    /**
     * @param topDeputies The first entries of {@code byDeputy}.
     * @param byDeputy      All deputies with spending in the filter, from highest to lowest.
     */
    public record Overview(long total, long entries, int deputies, List<MonthValue> monthlySeries,
                           List<CategorySpending> byCategory, List<DeputySpending> topDeputies,
                           List<PartySpending> byParty, List<DeputySpending> byDeputy, List<StateSpending> byState) {}

    /**
     * Expense entries above their own category's limit (outlier lab).
     *
     * @param limits  Per category: limit and median, in cents. Categories missing from the map are not assessed.
     * @param order    "razao" (amount ÷ limit, default), "valor" or "data".
     */
    public record UnusualEntriesFilter(int year, Map<Integer, long[]> limits, Integer category, String order, int page,
                                 int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    /** @param limit The category's limit under the chosen criterion; {@code median}, its median (cents). */
    public record UnusualEntry(int deputyId, String deputy, String party, String stateCode, int categoryId,
                                    String category, Integer supplierId, String supplier, String cnpjCpf,
                                    LocalDate date, String documentNumber, long value, long limit, long median,
                                    String documentUrl) {}

    public record SupplierFilter(int year, String search, Integer category, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    /** @param id Internal id (a supplier has no Chamber id; the CNPJ/CPF is the public identifier). */
    public record Supplier(int id, String name, String cnpjCpf, long total, int entries, int deputies) {}

    public record SupplierDetail(int id, String name, String cnpjCpf, int year, long total, int entries,
                                    List<DeputySpending> byDeputy, List<MonthValue> monthlySeries,
                                    List<CategorySpending> byCategory) {}
}
