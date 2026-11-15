package br.dev.gfmachado.nexopublico.core.model.query;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Modelos de consulta do panorama de gastos e de fornecedores. Valores em centavos. */
public final class SpendingQueries {

    private SpendingQueries() {}

    /** @param party Sigla do partido na data da despesa. */
    public record Filter(int year, Integer month, String party, String stateCode, Integer category) {}

    public record MonthValue(int month, long total) {}

    public record DeputySpending(int id, String name, String party, String stateCode, long total, int entries) {}

    public record PartySpending(String acronym, long total, int deputies) {}

    public record StateSpending(String stateCode, long total, int deputies) {}

    /**
     * @param topDeputies Os primeiros de porDeputado.
     * @param byDeputy      Todos os deputados com gasto no filtro, do maior para o menor.
     */
    public record Overview(long total, long entries, int deputies, List<MonthValue> monthlySeries,
                           List<CategorySpending> byCategory, List<DeputySpending> topDeputies,
                           List<PartySpending> byParty, List<DeputySpending> byDeputy, List<StateSpending> byState) {}

    /**
     * Lançamentos acima do limite da própria categoria (laboratório de outliers).
     *
     * @param limits  Por categoria: limite e mediana, em centavos. Categorias fora do mapa não são avaliadas.
     * @param order    "razao" (valor ÷ limite, padrão), "valor" ou "data".
     */
    public record UnusualEntriesFilter(int year, Map<Integer, long[]> limits, Integer category, String order, int page,
                                 int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    /** @param limit Limite da categoria no critério escolhido; {@code mediana}, a mediana dela (centavos). */
    public record UnusualEntry(int deputyId, String deputy, String party, String stateCode, int categoryId,
                                    String category, Integer supplierId, String supplier, String cnpjCpf,
                                    LocalDate date, String numDocumento, long value, long limit, long median,
                                    String documentUrl) {}

    public record SupplierFilter(int year, String search, Integer category, int page, int size) {
        public long offset() { return (long) (page - 1) * size; }
    }

    /** @param id Id interno (fornecedor não tem id na Câmara; o CNPJ/CPF é a identificação pública). */
    public record Supplier(int id, String name, String cnpjCpf, long total, int entries, int deputies) {}

    public record SupplierDetail(int id, String name, String cnpjCpf, int year, long total, int entries,
                                    List<DeputySpending> byDeputy, List<MonthValue> monthlySeries,
                                    List<CategorySpending> byCategory) {}
}
