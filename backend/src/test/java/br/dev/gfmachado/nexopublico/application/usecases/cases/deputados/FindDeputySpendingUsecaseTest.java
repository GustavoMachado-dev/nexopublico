package br.dev.gfmachado.nexopublico.application.usecases.cases.deputados;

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

    private static final DeputySummary DEPUTADO = new DeputySummary(10, 62881, "Fulano");

    private ExpenseCriteria criterioRecebido;

    private final ExpensePort despesas = new ExpensePort() {
        @Override public Page<Expense> listar(ExpenseCriteria c) {
            criterioRecebido = c;
            return new Page<>(List.of(despesa(1, 5_000), despesa(2, 90_000)), c.pagina(), c.tamanho(), 42);
        }
        @Override public List<CategorySpending> totaisPorCategoria(int deputadoId, int ano, Integer mes) {
            return List.of(new CategorySpending(3, "COMBUSTÍVEIS", 95_000, 2), new CategorySpending(4, "TELEFONIA", 1_000, 1));
        }
        @Override public List<Long> totaisPorMes(int deputadoId, int ano) {
            return List.of(0L, 0L, 0L, 0L, 0L, 0L, 96_000L, 0L, 0L, 0L, 0L, 0L);
        }
        @Override public int substituirAno(int ano, Stream<AllowanceEntry> l, int cargaId, IntConsumer v) { throw new UnsupportedOperationException(); }
        @Override public Map<Integer, long[]> valoresPorCategoria(int ano) { throw new UnsupportedOperationException(); }
    };

    private final SpendingSummaryPort resumos = new SpendingSummaryPort() {
        @Override public Map<Integer, CategoryStatistics> estatisticas(int ano) {
            return Map.of(3, new CategoryStatistics(3, 1000, 5_000, 1_000, 9_000));
        }
        @Override public OptionalLong medianaGastoAnual(int ano) { return OptionalLong.of(300_000); }
        @Override public void recalcularAno(int ano, Collection<CategoryStatistics> e) { throw new UnsupportedOperationException(); }
    };

    private final FindDeputySpendingUsecase usecase = new FindDeputySpendingUsecase(
            id -> id == 62881 ? Optional.of(DEPUTADO) : Optional.empty(), despesas, resumos);

    private static Expense despesa(long id, long valor) {
        return new Expense(id, 2024, 7, LocalDate.of(2024, 7, 1), 3, "COMBUSTÍVEIS", "Posto", "1", "n",
                valor, 0, valor, null);
    }

    @Test
    void montaTotaisPaginaEAvaliacao() {
        DeputySpendingResultDTO r = usecase.executar(new DeputySpendingFilterDTO(62881, 2024, null, null, 2, 20));

        assertThat(criterioRecebido).isEqualTo(new ExpenseCriteria(10, 2024, null, null, 2, 20));
        assertThat(r.totalLiquido()).isEqualTo(96_000);
        assertThat(r.lancamentos()).isEqualTo(3);
        assertThat(r.medianaCamaraAnual()).isEqualTo(300_000);
        assertThat(r.lancamentosPagina().total()).isEqualTo(42);
        assertThat(r.lancamentosPagina().itens())
                .extracting(d -> d.acimaDoPadrao())
                .containsExactly(false, true);
    }

    @Test
    void comFiltroDeMesNaoComparaComMedianaAnual() {
        DeputySpendingResultDTO r = usecase.executar(new DeputySpendingFilterDTO(62881, 2024, 7, null, 1, 20));
        assertThat(r.medianaCamaraAnual()).isNull();
    }

    @Test
    void deputadoInexistente() {
        assertThatThrownBy(() -> usecase.executar(new DeputySpendingFilterDTO(1, 2024, null, null, 1, 20)))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
