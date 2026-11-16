package br.dev.gfmachado.nexopublico.presentation.request;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.BindParam;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Query params of GET /api/deputados/{id}/gastos. All optional.
 *
 * @param year     Default: current year. The allowance has data since 2008.
 * @param month    1 to 12; without it, the whole year.
 * @param category Expense category id.
 * @param page     Default: 1.
 * @param items    Default: 20; maximum: 50.
 */
public record DeputySpendingRequest(
        @BindParam("ano") @Parameter(name = "ano") @Min(2008) @Max(2100) Integer year,
        @BindParam("mes") @Parameter(name = "mes") @Min(1) @Max(12)      Integer month,
        @BindParam("categoria") @Parameter(name = "categoria") @Min(1)               Integer category,
        @BindParam("pagina") @Parameter(name = "pagina") @Min(1)               Integer page,
        @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50)      Integer items
) {}
