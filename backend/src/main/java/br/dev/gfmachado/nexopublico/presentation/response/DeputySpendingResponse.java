package br.dev.gfmachado.nexopublico.presentation.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Resposta de GET /api/deputados/{id}/gastos. Valores em reais.
 */
public record DeputySpendingResponse(
        Deputy                          deputado,
        DatePeriod                           periodo,
        Summary                            resumo,
        List<Category>                   porCategoria,
        List<MonthValue>                    porMes,
        PageResponse<Entry>        lancamentos
) {

    /** Gasto de um mês do ano (sempre os 12 meses, sem o filtro de mês). */
    public record MonthValue(int mes, BigDecimal total) {}

    /** @param id Id do deputado na Câmara. */
    public record Deputy(int id, String nome) {}

    /** @param mes Null quando o período é o ano inteiro. */
    public record DatePeriod(int ano, Integer mes) {}

    /**
     * @param totalLiquido       Total do período, todas as categorias.
     * @param medianaCamaraAnual Mediana do gasto anual dos deputados no ano; null com filtro de mês.
     */
    public record Summary(BigDecimal totalLiquido, int lancamentos, BigDecimal medianaCamaraAnual) {}

    public record Category(int id, String nome, BigDecimal total, int lancamentos) {}

    /**
     * @param acimaDoPadrao Valor atípico para a categoria no ano. Não indica irregularidade.
     */
    public record Entry(
            LocalDate  data,
            int        mes,
            int        categoriaId,
            String     categoria,
            String     fornecedor,
            String     cnpjCpf,
            String     numDocumento,
            BigDecimal valorDocumento,
            BigDecimal valorGlosa,
            BigDecimal valorLiquido,
            String     urlDocumento,
            boolean    acimaDoPadrao
    ) {}
}
