package br.dev.gfmachado.nexopublico.application.usecases.cases.deputies;

import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingFilterDTO;
import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingResultDTO;
import br.dev.gfmachado.nexopublico.core.exception.ResourceNotFoundException;
import br.dev.gfmachado.nexopublico.core.model.ExpenseCriteria;
import br.dev.gfmachado.nexopublico.core.model.DeputySummary;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.CategoryStatistics;
import br.dev.gfmachado.nexopublico.core.model.CategorySpending;
import br.dev.gfmachado.nexopublico.core.model.AllowanceEntry;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.core.port.ExpensePort;
import br.dev.gfmachado.nexopublico.core.port.SpendingSummaryPort;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.IntConsumer;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pipeline de leitura com portas simuladas: sem banco, sem Spring. */
class FindDeputySpendingUsecaseTest {

    private static final DeputySummary DEPUTY = new DeputySummary(10, 62881, "Fulano");

    private ExpenseCriteria receivedCriterion;

    private final ExpensePort expenses = new ExpensePort() {
        @Override public Page<Expense> list(ExpenseCriteria c) {
            receivedCriterion = c;
            return new Page<>(List.of(expense(1, 5_000), expense(2, 90_000)), c.page(), c.size(), 42);
        }
        @Override public List<CategorySpending> totalsByCategory(int deputyId, int year, Integer month) {
            return List.of(new CategorySpending(3, "COMBUSTÍVEIS", 95_000, 2), new CategorySpending(4, "TELEFONIA", 1_000, 1));
        }
        @Override public List<Long> totalsByMonth(int deputyId, int year) {
            return List.of(0L, 0L, 0L, 0L, 0L, 0L, 96_000L, 0L, 0L, 0L, 0L, 0L);
        }
        @Override public int replaceYear(int year, Stream<AllowanceEntry> l, int loadId, IntConsumer v) { throw new UnsupportedOperationException(); }
        @Override public Map<Integer, long[]> valuesByCategory(int year) { throw new UnsupportedOperationException(); }
    };

    private final SpendingSummaryPort summaries = new SpendingSummaryPort() {
        @Override public Map<Integer, CategoryStatistics> statistics(int year) {
            return Map.of(3, new CategoryStatistics(3, 1000, 5_000, 1_000, 9_000));
        }
        @Override public OptionalLong annualSpendingMedian(int year) { return OptionalLong.of(300_000); }
        @Override public void recalculateYear(int year, Collection<CategoryStatistics> e) { throw new UnsupportedOperationException(); }
    };

    private final FindDeputySpendingUsecase usecase = new FindDeputySpendingUsecase(
            id -> id == 62881 ? Optional.of(DEPUTY) : Optional.empty(), expenses, summaries);

    private static Expense expense(long id, long value) {
        return new Expense(id, 2024, 7, LocalDate.of(2024, 7, 1), 3, "COMBUSTÍVEIS", "Posto", "1", "n",
                value, 0, value, null);
    }

    @Test
    void buildsTotalsPageAndEvaluation() {
        DeputySpendingResultDTO r = usecase.execute(new DeputySpendingFilterDTO(62881, 2024, null, null, 2, 20));

        assertThat(receivedCriterion).isEqualTo(new ExpenseCriteria(10, 2024, null, null, 2, 20));
        assertThat(r.netTotal()).isEqualTo(96_000);
        assertThat(r.entries()).isEqualTo(3);
        assertThat(r.annualChamberMedian()).isEqualTo(300_000);
        assertThat(r.entriesPage().total()).isEqualTo(42);
        assertThat(r.entriesPage().items())
                .extracting(d -> d.aboveNormal())
                .containsExactly(false, true);
    }

    @Test
    void withMonthFilterDoesNotCompareWithAnnualMedian() {
        DeputySpendingResultDTO r = usecase.execute(new DeputySpendingFilterDTO(62881, 2024, 7, null, 1, 20));
        assertThat(r.annualChamberMedian()).isNull();
    }

    @Test
    void missingDeputy() {
        assertThatThrownBy(() -> usecase.execute(new DeputySpendingFilterDTO(1, 2024, null, null, 1, 20)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
