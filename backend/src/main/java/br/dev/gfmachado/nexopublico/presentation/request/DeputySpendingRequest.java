package br.dev.gfmachado.nexopublico.presentation.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Query params de GET /api/deputados/{id}/gastos. Todos opcionais.
 *
 * @param ano       Padrão: ano atual. A cota tem dados desde 2008.
 * @param mes       1 a 12; sem ele, o ano inteiro.
 * @param categoria Id da categoria de despesa.
 * @param pagina    Padrão: 1.
 * @param itens     Padrão: 20; máximo: 50.
 */
public record DeputySpendingRequest(
        @Min(2008) @Max(2100) Integer ano,
        @Min(1) @Max(12)      Integer mes,
        @Min(1)               Integer categoria,
        @Min(1)               Integer pagina,
        @Min(1) @Max(50)      Integer itens
) {}
