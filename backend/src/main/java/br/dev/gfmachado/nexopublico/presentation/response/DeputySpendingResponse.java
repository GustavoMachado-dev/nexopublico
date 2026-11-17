package br.dev.gfmachado.nexopublico.presentation.response;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Response of GET /api/deputados/{id}/gastos. Amounts in reais.
 */
public record DeputySpendingResponse(
        @JsonProperty("deputado") Deputy                          deputy,
        @JsonProperty("periodo") DatePeriod                           period,
        @JsonProperty("resumo") Summary                            summary,
        @JsonProperty("porCategoria") List<Category>                   byCategory,
        @JsonProperty("porMes") List<MonthValue>                    byMonth,
        @JsonProperty("lancamentos") PageResponse<Entry>        entries
) {

    /** Spending for one month of the year (always the 12 months, without the month filter). */
    public record MonthValue(@JsonProperty("mes") int month, BigDecimal total) {}

    /** @param id Deputy id in the Chamber. */
    public record Deputy(int id, @JsonProperty("nome") String name) {}

    /** @param month Null when the period is the whole year. */
    public record DatePeriod(@JsonProperty("ano") int year, @JsonProperty("mes") Integer month) {}

    /**
     * @param netTotal            Total for the period, all categories.
     * @param annualChamberMedian Median of the deputies' annual spending in the year; null with a month filter.
     */
    public record Summary(@JsonProperty("totalLiquido") BigDecimal netTotal, @JsonProperty("lancamentos") int entries, @JsonProperty("medianaCamaraAnual") BigDecimal annualChamberMedian) {}

    public record Category(int id, @JsonProperty("nome") String name, BigDecimal total, @JsonProperty("lancamentos") int entries) {}

    /**
     * @param aboveNormal Atypical amount for the category in the year. Does not indicate irregularity.
     */
    public record Entry(
            @JsonProperty("data") LocalDate  date,
            @JsonProperty("mes") int        month,
            @JsonProperty("categoriaId") int        categoryId,
            @JsonProperty("categoria") String     category,
            @JsonProperty("fornecedor") String     supplier,
            String     cnpjCpf,
            @JsonProperty("numDocumento") String     documentNumber,
            @JsonProperty("valorDocumento") BigDecimal documentAmount,
            @JsonProperty("valorGlosa") BigDecimal disallowedAmount,
            @JsonProperty("valorLiquido") BigDecimal netAmount,
            @JsonProperty("urlDocumento") String     documentUrl,
            @JsonProperty("acimaDoPadrao") boolean    aboveNormal
    ) {}
}
