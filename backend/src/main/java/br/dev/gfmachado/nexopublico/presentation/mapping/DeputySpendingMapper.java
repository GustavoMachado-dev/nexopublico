package br.dev.gfmachado.nexopublico.presentation.mapping;

import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingFilterDTO;
import br.dev.gfmachado.nexopublico.application.dto.DeputySpendingResultDTO;
import br.dev.gfmachado.nexopublico.core.model.Expense;
import br.dev.gfmachado.nexopublico.core.model.AssessedExpense;
import br.dev.gfmachado.nexopublico.core.model.Page;
import br.dev.gfmachado.nexopublico.presentation.request.DeputySpendingRequest;
import br.dev.gfmachado.nexopublico.presentation.response.DeputySpendingResponse;
import br.dev.gfmachado.nexopublico.presentation.response.PageResponse;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.stream.IntStream;

/** DeputySpendingRequest → DeputySpendingFilterDTO e DeputySpendingResultDTO → DeputySpendingResponse. */
@Component
public class DeputySpendingMapper {

    static final int PAGINA_PADRAO = 1;
    static final int ITENS_PADRAO = 20;

    private final DefaultPeriods padrao;

    public DeputySpendingMapper(DefaultPeriods padrao) {
        this.padrao = padrao;
    }

    public DeputySpendingFilterDTO toDto(int idCamara, DeputySpendingRequest r) {
        return new DeputySpendingFilterDTO(
                idCamara,
                r.ano() != null ? r.ano() : padrao.anoDespesas(),
                r.mes(),
                r.categoria(),
                r.pagina() != null ? r.pagina() : PAGINA_PADRAO,
                r.itens() != null ? r.itens() : ITENS_PADRAO);
    }

    public DeputySpendingResponse toResponse(DeputySpendingResultDTO r) {
        Page<AssessedExpense> p = r.lancamentosPagina();
        return new DeputySpendingResponse(
                new DeputySpendingResponse.Deputy(r.deputado().idCamara(), r.deputado().nomeParlamentar()),
                new DeputySpendingResponse.DatePeriod(r.ano(), r.mes()),
                new DeputySpendingResponse.Summary(
                        reais(r.totalLiquido()), r.lancamentos(),
                        r.medianaCamaraAnual() == null ? null : reais(r.medianaCamaraAnual())),
                r.porCategoria().stream()
                        .map(c -> new DeputySpendingResponse.Category(
                                c.tipoDespesaId(), c.categoria(), reais(c.totalLiquido()), c.lancamentos()))
                        .toList(),
                IntStream.range(0, r.porMes().size())
                        .mapToObj(i -> new DeputySpendingResponse.MonthValue(i + 1, reais(r.porMes().get(i))))
                        .toList(),
                new PageResponse<>(
                        p.itens().stream().map(DeputySpendingMapper::lancamento).toList(),
                        p.pagina(), p.tamanho(), p.total(), p.totalPaginas()));
    }

    private static DeputySpendingResponse.Entry lancamento(AssessedExpense a) {
        Expense d = a.despesa();
        return new DeputySpendingResponse.Entry(
                d.dataDocumento(), d.mes(), d.tipoDespesaId(), d.categoria(), d.fornecedor(), d.cnpjCpf(),
                d.numDocumento(), reais(d.valorDocumento()), reais(d.valorGlosa()), reais(d.valorLiquido()),
                d.urlDocumento(), a.acimaDoPadrao());
    }

    /** Centavos → reais com 2 casas, sem erro de ponto flutuante. */
    static BigDecimal reais(long centavos) {
        return BigDecimal.valueOf(centavos, 2);
    }
}
