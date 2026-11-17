package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingFilterDTO;
import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingResultDTO;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.presentation.request.DeputySpendingRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputySpendingResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.stream.IntStream;

/** DeputySpendingRequest → DeputySpendingFilterDTO and DeputySpendingResultDTO → DeputySpendingResponse. */
@Component
public class DeputySpendingMapper {

    static final int DEFAULT_PAGE = 1;
    static final int DEFAULT_ITEMS = 20;

    private final DefaultPeriods defaults;

    public DeputySpendingMapper(DefaultPeriods defaults) {
        this.defaults = defaults;
    }

    public DeputySpendingFilterDTO toDto(int chamberId, DeputySpendingRequest r) {
        return new DeputySpendingFilterDTO(
                chamberId,
                r.year() != null ? r.year() : defaults.expensesYear(),
                r.month(),
                r.category(),
                r.page() != null ? r.page() : DEFAULT_PAGE,
                r.items() != null ? r.items() : DEFAULT_ITEMS);
    }

    public DeputySpendingResponse toResponse(DeputySpendingResultDTO r) {
        Page<AssessedExpense> p = r.entriesPage();
        return new DeputySpendingResponse(
                new DeputySpendingResponse.Deputy(r.deputy().chamberId(), r.deputy().parliamentaryName()),
                new DeputySpendingResponse.DatePeriod(r.year(), r.month()),
                new DeputySpendingResponse.Summary(
                        brl(r.netTotal()), r.entries(),
                        r.annualChamberMedian() == null ? null : brl(r.annualChamberMedian())),
                r.byCategory().stream()
                        .map(c -> new DeputySpendingResponse.Category(
                                c.expenseKindId(), c.category(), brl(c.netTotal()), c.entries()))
                        .toList(),
                IntStream.range(0, r.byMonth().size())
                        .mapToObj(i -> new DeputySpendingResponse.MonthValue(i + 1, brl(r.byMonth().get(i))))
                        .toList(),
                new PageResponse<>(
                        p.items().stream().map(DeputySpendingMapper::entry).toList(),
                        p.page(), p.size(), p.total(), p.totalPages()));
    }

    private static DeputySpendingResponse.Entry entry(AssessedExpense a) {
        Expense d = a.expense();
        return new DeputySpendingResponse.Entry(
                d.documentDate(), d.month(), d.expenseKindId(), d.category(), d.supplier(), d.cnpjCpf(),
                d.documentNumber(), brl(d.documentAmount()), brl(d.disallowedAmount()), brl(d.netAmount()),
                d.documentUrl(), a.aboveNormal());
    }

    /** Cents → reais with 2 decimal places, without floating-point error. */
    static BigDecimal brl(long cents) {
        return BigDecimal.valueOf(cents, 2);
    }
}
