package br.dev.gfmachado.nexopublico.core.model.consulta;

import br.dev.gfmachado.nexopublico.core.model.CategorySpending;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Modelos de consulta do panorama de gastos e de fornecedores. Valores em centavos. */
public final class SpendingQueries {

    private SpendingQueries() {}

    /** @param partido Sigla do partido na data da despesa. */
    public record Filter(int ano, Integer mes, String partido, String uf, Integer categoria) {}

    public record MonthValue(int mes, long total) {}

    public record DeputySpending(int id, String nome, String partido, String uf, long total, int lancamentos) {}

    public record PartySpending(String sigla, long total, int deputados) {}

    public record StateSpending(String uf, long total, int deputados) {}

    /**
     * @param maioresDeputados Os primeiros de porDeputado.
     * @param porDeputado      Todos os deputados com gasto no filtro, do maior para o menor.
     */
    public record Overview(long total, long lancamentos, int deputados, List<MonthValue> serieMensal,
                           List<CategorySpending> porCategoria, List<DeputySpending> maioresDeputados,
                           List<PartySpending> porPartido, List<DeputySpending> porDeputado, List<StateSpending> porUf) {}

    /**
     * Lançamentos acima do limite da própria categoria (laboratório de outliers).
     *
     * @param limites  Por categoria: limite e mediana, em centavos. Categorias fora do mapa não são avaliadas.
     * @param ordem    "razao" (valor ÷ limite, padrão), "valor" ou "data".
     */
    public record UnusualEntriesFilter(int ano, Map<Integer, long[]> limites, Integer categoria, String ordem, int pagina,
                                 int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    /** @param limite Limite da categoria no critério escolhido; {@code mediana}, a mediana dela (centavos). */
    public record UnusualEntry(int deputadoId, String deputado, String partido, String uf, int categoriaId,
                                    String categoria, Integer fornecedorId, String fornecedor, String cnpjCpf,
                                    LocalDate data, String numDocumento, long valor, long limite, long mediana,
                                    String urlDocumento) {}

    public record SupplierFilter(int ano, String busca, Integer categoria, int pagina, int tamanho) {
        public long deslocamento() { return (long) (pagina - 1) * tamanho; }
    }

    /** @param id Id interno (fornecedor não tem id na Câmara; o CNPJ/CPF é a identificação pública). */
    public record Supplier(int id, String nome, String cnpjCpf, long total, int lancamentos, int deputados) {}

    public record SupplierDetail(int id, String nome, String cnpjCpf, int ano, long total, int lancamentos,
                                    List<DeputySpending> porDeputado, List<MonthValue> serieMensal,
                                    List<CategorySpending> porCategoria) {}
}
