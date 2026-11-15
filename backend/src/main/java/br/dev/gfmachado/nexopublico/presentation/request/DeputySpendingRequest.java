package br.dev.gfmachado.nexopublico.presentation.request;

import io.swagger.v3.oas.annotations.Parameter;
import org.springframework.web.bind.annotation.BindParam;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Query params de GET /api/deputados/{id}/gastos. Todos opcionais.
 *
 * @param year       Padrão: ano atual. A cota tem dados desde 2008.
 * @param month       1 a 12; sem ele, o ano inteiro.
 * @param category Id da categoria de despesa.
 * @param page    Padrão: 1.
 * @param items     Padrão: 20; máximo: 50.
 */
public record DeputySpendingRequest(
        @BindParam("ano") @Parameter(name = "ano") @Min(2008) @Max(2100) Integer year,
        @BindParam("mes") @Parameter(name = "mes") @Min(1) @Max(12)      Integer month,
        @BindParam("categoria") @Parameter(name = "categoria") @Min(1)               Integer category,
        @BindParam("pagina") @Parameter(name = "pagina") @Min(1)               Integer page,
        @BindParam("itens") @Parameter(name = "itens") @Min(1) @Max(50)      Integer items
) {}
