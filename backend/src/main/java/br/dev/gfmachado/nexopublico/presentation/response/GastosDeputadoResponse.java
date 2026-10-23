package br.dev.gfmachado.nexopublico.presentation.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Resposta de GET /api/deputados/{id}/gastos. Valores em reais.
 */
public record GastosDeputadoResponse(
        Deputado                          deputado,
        Periodo                           periodo,
        Resumo                            resumo,
        List<Categoria>                   porCategoria,
        List<ValorMes>                    porMes,
        PaginaResponse<Lancamento>        lancamentos
) {

    /** Gasto de um mês do ano (sempre os 12 meses, sem o filtro de mês). */
    public record ValorMes(int mes, BigDecimal total) {}

    /** @param id Id do deputado na Câmara. */
    public record Deputado(int id, String nome) {}

    /** @param mes Null quando o período é o ano inteiro. */
    public record Periodo(int ano, Integer mes) {}

    /**
     * @param totalLiquido       Total do período, todas as categorias.
     * @param medianaCamaraAnual Mediana do gasto anual dos deputados no ano; null com filtro de mês.
     */
    public record Resumo(BigDecimal totalLiquido, int lancamentos, BigDecimal medianaCamaraAnual) {}

    public record Categoria(int id, String nome, BigDecimal total, int lancamentos) {}

    /**
     * @param acimaDoPadrao Valor atípico para a categoria no ano. Não indica irregularidade.
     */
    public record Lancamento(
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
