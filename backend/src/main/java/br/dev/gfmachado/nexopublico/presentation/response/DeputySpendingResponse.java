package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Resposta de GET /api/deputados/{id}/gastos. Valores em reais.
 */
public record DeputySpendingResponse(
        @JsonProperty("deputado") Deputy                          deputy,
        @JsonProperty("periodo") DatePeriod                           period,
        @JsonProperty("resumo") Summary                            summary,
        @JsonProperty("porCategoria") List<Category>                   byCategory,
        @JsonProperty("porMes") List<MonthValue>                    byMonth,
        @JsonProperty("lancamentos") PageResponse<Entry>        entries
) {

    /** Gasto de um mês do ano (sempre os 12 meses, sem o filtro de mês). */
    public record MonthValue(@JsonProperty("mes") int month, BigDecimal total) {}

    /** @param id Id do deputado na Câmara. */
    public record Deputy(int id, @JsonProperty("nome") String name) {}

    /** @param month Null quando o período é o ano inteiro. */
    public record DatePeriod(@JsonProperty("ano") int year, @JsonProperty("mes") Integer month) {}

    /**
     * @param netTotal       Total do período, todas as categorias.
     * @param annualChamberMedian Mediana do gasto anual dos deputados no ano; null com filtro de mês.
     */
    public record Summary(@JsonProperty("totalLiquido") BigDecimal netTotal, @JsonProperty("lancamentos") int entries, @JsonProperty("medianaCamaraAnual") BigDecimal annualChamberMedian) {}

    public record Category(int id, @JsonProperty("nome") String name, BigDecimal total, @JsonProperty("lancamentos") int entries) {}

    /**
     * @param aboveNormal Valor atípico para a categoria no ano. Não indica irregularidade.
     */
    public record Entry(
            @JsonProperty("data") LocalDate  date,
            @JsonProperty("mes") int        month,
            @JsonProperty("categoriaId") int        categoryId,
            @JsonProperty("categoria") String     category,
            @JsonProperty("fornecedor") String     supplier,
            String     cnpjCpf,
            String     numDocumento,
            @JsonProperty("valorDocumento") BigDecimal documentAmount,
            @JsonProperty("valorGlosa") BigDecimal disallowedAmount,
            @JsonProperty("valorLiquido") BigDecimal netAmount,
            @JsonProperty("urlDocumento") String     documentUrl,
            @JsonProperty("acimaDoPadrao") boolean    aboveNormal
    ) {}
}
